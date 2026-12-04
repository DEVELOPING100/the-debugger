# LabLine grouping service (SCRUM-10, SCRUM-22)

A small Python Flask service that groups similar help-request questions using
TF-IDF and agglomerative clustering. The Spring Boot app calls it from
`FlaskQuestionGrouper.java` when a TA clicks **Find similar questions** on the TA page.

If this service is not running, LabLine still works: the TA page just shows
every question on its own (no groups).

## Run it (Windows)

From the `grouping-service` folder:

```
py -m venv .venv
.venv\Scripts\activate
pip install -r requirements.txt
python app.py
```

It listens on `http://localhost:5000`. Check it with http://localhost:5000/health,
which should show `{"status": "ok"}`. Leave this window open, then start the Spring
Boot app in another window as usual.

Next time, only `.venv\Scripts\activate` and `python app.py` are needed.

## Tests

```
python -m pytest
```

## How it connects

| | |
|---|---|
| Java setting | `labline.grouping.url` in `application.properties` (default `http://localhost:5000`, or set the `GROUPING_URL` environment variable) |
| Request | `POST /group` with `{"requests": [{"id": 1, "description": "..."}]}` |
| Response | `{"clusters": [{"cluster_id": "c1", "label": "null pointer", "request_ids": [1, 2]}]}` |

Every request sent comes back in exactly one cluster. A question made only of common
words ("it is not working") is kept on its own rather than grouped.
`DISTANCE_THRESHOLD` in `app.py` controls how similar questions must be to group
(0.95, the best setting from spike SCRUM-17).
