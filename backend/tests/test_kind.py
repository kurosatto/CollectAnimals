from app.classifier import Prediction
from app.kind import rude
from test_api import client, fake, signup, upload  # noqa: F401  (fixtures)


def test_strong_words_are_caught_in_any_disguise():
    for text in ["what the fuck", "FUUUCK", "sh1t photo", "f.u.c.k", "you b!tch", "fuckface", "a$$hole"]:
        assert rude(text), text


def test_animal_words_and_ordinary_text_pass():
    for text in ["Great Tit", "Blue-footed Booby", "European Shag", "Dickcissel", "Woodcock", "bastard wing",
                 "pussy willow by the pond", "this hit me", "Shiitake log", "fire retardant", "Scientific name: Sciurus niger",
                 "Nice shot!", "cockatoo"]:
        assert not rude(text), text


def test_comments_and_usernames_are_checked(client, fake):
    r = client.post("/auth/register", json={"email": "a@example.com", "username": "fuckboy",
                                            "password": "password123", "state": "CA"})
    assert r.status_code == 422 and "kinder" in r.json()["detail"]
    ana = signup(client, "ana")
    fake.next = [Prediction("coyote", 0.95)]
    upload(client, ana)
    photo = client.get("/me/album", headers=ana).json()["photos"][0]["id"]
    assert client.post(f"/photos/{photo}/comments", headers=ana, json={"body": "holy sh1t"}).status_code == 422
    assert client.post(f"/photos/{photo}/comments", headers=ana, json={"body": "What a shot!"}).status_code == 201
