"""Unit tests for the question-grouping service (SCRUM-10, SCRUM-22).

Uses Flask's test client, so no server needs to be running.
Run from this folder:  python -m pytest
"""
import pytest

from app import app


@pytest.fixture
def client():
    app.config["TESTING"] = True
    return app.test_client()


def group(client, requests_):
    """Sends requests the way FlaskQuestionGrouper.java does and returns the clusters."""
    response = client.post("/group", json={"requests": requests_})
    assert response.status_code == 200
    return response.get_json()["clusters"]


def ids_in(clusters):
    return sorted(i for cluster in clusters for i in cluster["request_ids"])


def test_health_check(client):
    assert client.get("/health").get_json() == {"status": "ok"}


def test_no_requests_gives_no_clusters(client):
    assert group(client, []) == []


def test_one_request_comes_back_on_its_own(client):
    clusters = group(client, [{"id": 7, "description": "My while loop never stops"}])

    assert clusters == [{"cluster_id": "c1", "label": "", "request_ids": [7]}]


def test_similar_questions_share_a_cluster(client):
    clusters = group(client, [
        {"id": 101, "description": "NullPointerException when I call getName()"},
        {"id": 102, "description": "Getting a NullPointerException in my Student class"},
        {"id": 103, "description": "How do I connect Spring Boot to the Postgres database?"},
    ])

    null_pointer = next(c for c in clusters if 101 in c["request_ids"])
    assert sorted(null_pointer["request_ids"]) == [101, 102]
    assert "nullpointerexception" in null_pointer["label"]
    assert 103 not in null_pointer["request_ids"]


def test_every_request_comes_back_exactly_once(client):
    requests_ = [
        {"id": 1, "description": "NullPointerException in my loop"},
        {"id": 2, "description": "NullPointerException calling getName"},
        {"id": 3, "description": "JUnit test fails with Mockito"},
        {"id": 4, "description": "Mockito mock returns null in my JUnit test"},
        {"id": 5, "description": "Postgres database connection refused"},
    ]

    clusters = group(client, requests_)

    assert ids_in(clusters) == [1, 2, 3, 4, 5]
    assert [c["cluster_id"] for c in clusters] == [f"c{n}" for n in range(1, len(clusters) + 1)]


def test_questions_with_only_common_words_do_not_crash(client):
    clusters = group(client, [
        {"id": 1, "description": "it is not working"},
        {"id": 2, "description": "help me please"},
    ])

    assert ids_in(clusters) == [1, 2]


def test_a_vague_question_stays_on_its_own_and_the_rest_still_group(client):
    clusters = group(client, [
        {"id": 1, "description": "NullPointerException in my loop"},
        {"id": 2, "description": "it is not"},
        {"id": 3, "description": "NullPointerException calling getName"},
    ])

    assert ids_in(clusters) == [1, 2, 3]
    assert {"cluster_id": "c2", "label": "", "request_ids": [2]} in clusters
    null_pointer = next(c for c in clusters if 1 in c["request_ids"])
    assert sorted(null_pointer["request_ids"]) == [1, 3]


def test_requests_without_id_or_text_are_ignored(client):
    clusters = group(client, [
        {"id": 1, "description": "NullPointerException in my loop"},
        {"id": 2, "description": "   "},
        {"description": "no id here"},
    ])

    assert ids_in(clusters) == [1]


def test_bad_body_is_rejected(client):
    response = client.post("/group", json={"wrong": []})

    assert response.status_code == 400
    assert "requests" in response.get_json()["error"]
