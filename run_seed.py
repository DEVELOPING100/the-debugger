import os
import psycopg

db_url = os.environ["DB_URL"].removeprefix("jdbc:")
sql = open("src/main/resources/db/data.sql", encoding="utf-8").read()

with psycopg.connect(
    db_url,
    user=os.environ["DB_USER"],
    password=os.environ["DB_PASSWORD"],
    autocommit=True,
) as conn:
    conn.execute(sql)

print("Seed data loaded.")