"""LabLine question-grouping service (SCRUM-10, SCRUM-22).

Groups similar help-request questions with TF-IDF + agglomerative clustering,
so a TA can answer a common problem once (broadcast, SCRUM-11).

Contract (from spike SCRUM-18), called by FlaskQuestionGrouper.java:
    POST /group  {"requests": [{"id": 1, "description": "..."}]}
    returns      {"clusters": [{"cluster_id": "c1", "label": "...", "request_ids": [1, 2]}]}
Every request sent comes back in exactly one cluster.

Run:  pip install -r requirements.txt   then   python app.py   (port 5000)
"""
import os

from flask import Flask, jsonify, request
from sklearn.cluster import AgglomerativeClustering
from sklearn.feature_extraction.text import TfidfVectorizer

# Cosine distance below which questions join the same cluster (best setting from spike SCRUM-17).
DISTANCE_THRESHOLD = 0.95
LABEL_WORDS = 2  # how many of a cluster's strongest words make its label

app = Flask(__name__)


@app.get("/health")
def health():
    """Lets you check the service is running: open http://localhost:5000/health."""
    return jsonify(status="ok")


@app.post("/group")
def group():
    body = request.get_json(silent=True)
    if not body or not isinstance(body.get("requests"), list):
        return jsonify(error='Body must be {"requests": [{"id": ..., "description": ...}]}'), 400

    requests_ = [r for r in body["requests"] if valid_request(r)]
    return jsonify(clusters=cluster_requests(requests_))


def valid_request(item):
    """A request needs an id and a non-empty description."""
    return (isinstance(item, dict) and item.get("id") is not None
            and isinstance(item.get("description"), str) and item["description"].strip() != "")


def cluster_requests(requests_):
    """Groups requests by how similar their descriptions are, numbered c1, c2, ..."""
    return [{"cluster_id": f"c{number}", "label": label,
             "request_ids": [r["id"] for r in members]}
            for number, (label, members) in enumerate(similar_groups(requests_), start=1)]


def similar_groups(requests_):
    """(label, requests) pairs. A question with no meaningful words stays on its own."""
    each_alone = [("", [r]) for r in requests_]
    if len(requests_) < 2:
        return each_alone

    vectorizer = TfidfVectorizer(lowercase=True, stop_words="english")
    try:
        vectors = vectorizer.fit_transform([r["description"] for r in requests_])
    except ValueError:
        # Every description was only stop words ("it is not working"): nothing to compare.
        return each_alone

    # Cosine similarity can't compare a question that has no words left after
    # removing stop words, so those are kept out of the clustering instead of
    # crashing the whole call (which would switch grouping off for everyone).
    has_words = vectors.getnnz(axis=1) > 0
    comparable = [i for i in range(len(requests_)) if has_words[i]]
    if len(comparable) < 2:
        return each_alone

    labels = AgglomerativeClustering(n_clusters=None, metric="cosine", linkage="average",
                                     distance_threshold=DISTANCE_THRESHOLD
                                     ).fit_predict(vectors[comparable].toarray())
    words = vectorizer.get_feature_names_out()

    groups = []
    for label in sorted(set(labels)):
        members = [comparable[i] for i, each in enumerate(labels) if each == label]
        groups.append((top_words(vectors, members, words), [requests_[i] for i in members]))
    without_words = [("", [requests_[i]]) for i in range(len(requests_)) if not has_words[i]]
    return groups + without_words


def top_words(vectors, members, words):
    """The cluster's strongest words, used as a short topic label for the TA."""
    strongest = vectors[members].sum(axis=0).A1.argsort()[::-1][:LABEL_WORDS]
    return " ".join(words[i] for i in strongest)


if __name__ == "__main__":
    app.run(host="127.0.0.1", port=int(os.environ.get("PORT", "5000")))
