"""Replaces the built-in grade scales of a freshly started app with two invented ones."""
import json
import sqlite3

SCALE_NAMES = {"es": ("Calificación con letras", "Boleta escolar")}
LETTERS = [("A+", 0.97), ("A", 0.93), ("A-", 0.90), ("B+", 0.87), ("B", 0.83), ("B-", 0.80), ("C+", 0.77),
           ("C", 0.73), ("C-", 0.70), ("D+", 0.67), ("D", 0.63), ("D-", 0.60), ("F", 0.01)]
SCHOOL = [("A", 0.90), ("B", 0.80), ("C", 0.70), ("D", 0.60), ("F", 0.01)]


def seed(database, preferences, language):
    names = SCALE_NAMES[language]
    db = sqlite3.connect(database)
    db.execute("PRAGMA foreign_keys = ON")
    db.execute("DELETE FROM grade_scale")
    db.execute("DELETE FROM weighted_grade")
    for key, (scale_id, name, grades) in enumerate(zip(("demo-letters", "demo-school"), names, (LETTERS, SCHOOL))):
        db.execute("INSERT INTO grade_scale (id, grade_scale_name, total_points, sort_key) VALUES (?,?,?,?)",
                   (scale_id, name, 10.0, key))
        db.executemany("INSERT INTO grade (uuid, named_grade, percentage, scale_id, sort_key) VALUES (?,?,?,?,?)",
                       [(f"{scale_id}-{i}", grade, share, scale_id, i) for i, (grade, share) in enumerate(grades)])
    db.commit()
    db.close()
    preferences.write_text(json.dumps({"lastSelectedGradeScaleId": "demo-letters"}))
