"""Local emulators only: one invented, already confirmed account and the example rubrics of the catalogue."""
import json, pathlib, sys, urllib.request, urllib.parse

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
import catalogue

REPOSITORY = pathlib.Path(__file__).resolve().parents[3]
AUTH, DB, NS = "http://127.0.0.1:9199", "http://127.0.0.1:9010", "demo-gs"
EMAIL, PASSWORD = "demo.teacher@example.com", "only-for-the-video-1"
def call(method, url, body=None, owner=True):
    headers = {"Content-Type": "application/json", **({"Authorization": "Bearer owner"} if owner else {})}
    request = urllib.request.Request(url, data=None if body is None else json.dumps(body).encode(), method=method, headers=headers)
    return json.loads(urllib.request.urlopen(request, timeout=30).read() or b"null")
def scales():
    """The invented grade scale catalogue of catalogue.py, so Import shows a list and no error."""
    countries = {}
    for (country, name), grades in catalogue.SCALES.items():
        countries.setdefault(country, []).append(name)
        scale = {"gradeScaleName": name, "country": country,
                 "grades": [{"gradeName": g, "percentage": s} for g, s in grades]}
        call("PUT", f"{DB}/gradeScales/{urllib.parse.quote(country + '_' + name)}.json?ns={NS}", scale)
    call("PUT", f"{DB}/countriesAndGrades.json?ns={NS}", countries)
def reset():
    call("DELETE", f"{AUTH}/emulator/v1/projects/demo-gs/accounts")
    call("DELETE", f"{DB}/.json?ns={NS}")
    user = call("POST", f"{AUTH}/identitytoolkit.googleapis.com/v1/accounts:signUp?key=x", {"email": EMAIL, "password": PASSWORD}, owner=False)
    call("POST", f"{AUTH}/identitytoolkit.googleapis.com/v1/projects/demo-gs/accounts:update", {"localId": user["localId"], "emailVerified": True})
    call("PUT", f"{DB}/.settings/rules.json?ns={NS}", json.loads((REPOSITORY / "firebase/database.rules.json").read_text()))
    call("PUT", f"{DB}/exampleRubrics/v1.json?ns={NS}", json.loads(catalogue.EXAMPLE_RUBRICS.read_text(encoding="utf-8")))
    scales()
if __name__ == "__main__":
    reset(); print("seeded")
