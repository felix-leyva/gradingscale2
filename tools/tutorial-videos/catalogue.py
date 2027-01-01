#!/usr/bin/env python3
"""Serves an invented grade scale catalogue on this computer, in place of the real one, for the import and rubric videos."""
import functools
import http.server
import json
import pathlib
import tempfile

EXAMPLE_RUBRICS = pathlib.Path(__file__).resolve().parents[2] / "firebase/catalogue/exampleRubrics.v1.json"
SCALES = {
    ("Mexico", "Secundaria 5-10"): [("10", 0.95), ("9", 0.85), ("8", 0.75), ("7", 0.65), ("6", 0.6), ("5", 0.01)],
    ("Mexico", "Preparatoria 0-100"): [("A", 0.9), ("B", 0.8), ("C", 0.7), ("D", 0.6), ("F", 0.01)],
    ("Spain", "ESO"): [("Sobresaliente", 0.9), ("Notable", 0.7), ("Bien", 0.6), ("Suficiente", 0.5), ("Insuficiente", 0.01)],
    ("Spain", "Bachillerato"): [("10", 0.95), ("8", 0.75), ("6", 0.55), ("5", 0.5), ("3", 0.01)],
    ("Germany", "Noten 1-6"): [("1", 0.92), ("2", 0.81), ("3", 0.67), ("4", 0.5), ("5", 0.3), ("6", 0.01)],
}


def write(root):
    (root / "gradeScales").mkdir()
    countries = {}
    for (country, name), grades in SCALES.items():
        countries.setdefault(country, []).append(name)
        scale = {"gradeScaleName": name, "country": country,
                 "grades": [{"gradeName": grade, "percentage": share} for grade, share in grades]}
        (root / "gradeScales" / f"{country}_{name}.json").write_text(json.dumps(scale))
    (root / "countriesAndGrades.json").write_text(json.dumps(countries))
    # the example rubrics as the owner uploads them, for the rubric video
    (root / "exampleRubrics" / "v1").mkdir(parents=True)
    for language, rubrics in json.loads(EXAMPLE_RUBRICS.read_text(encoding="utf-8")).items():
        (root / "exampleRubrics" / "v1" / f"{language}.json").write_text(json.dumps(rubrics), encoding="utf-8")


if __name__ == "__main__":
    with tempfile.TemporaryDirectory() as directory:
        write(pathlib.Path(directory))
        handler = functools.partial(http.server.SimpleHTTPRequestHandler, directory=directory)
        http.server.ThreadingHTTPServer(("127.0.0.1", 8099), handler).serve_forever()
