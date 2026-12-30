"""Replaces the built-in grade scales of a freshly started app with invented ones."""
import json
import sqlite3

SCALE_NAMES = {
    "es": {"letters": "Calificación con letras", "school": "Mi escuela"},
    "en": {"letters": "Letter grades", "school": "My school"},
    "de": {"letters": "Buchstabennoten", "school": "Meine Schule"},
}
SCALES = {
    "letters": [("A+", 0.97), ("A", 0.93), ("A-", 0.90), ("B+", 0.87), ("B", 0.83), ("B-", 0.80), ("C+", 0.77),
                ("C", 0.73), ("C-", 0.70), ("D+", 0.67), ("D", 0.63), ("D-", 0.60), ("F", 0.01)],
    # not linear, as in many schools
    "school": [("A", 0.85), ("B", 0.70), ("C", 0.50), ("D", 0.30), ("E", 0.0)],
}


def seed(database, preferences, language, scales):
    """`scales` are keys of SCALES; the first one is selected when the app starts."""
    db = sqlite3.connect(database)
    db.execute("PRAGMA foreign_keys = ON")
    db.execute("DELETE FROM grade_scale")
    db.execute("DELETE FROM weighted_grade")
    for position, key in enumerate(scales):
        scale_id = f"demo-{key}"
        db.execute("INSERT INTO grade_scale (id, grade_scale_name, total_points, sort_key) VALUES (?,?,?,?)",
                   (scale_id, SCALE_NAMES[language][key], 10.0, position))
        db.executemany("INSERT INTO grade (uuid, named_grade, percentage, scale_id, sort_key) VALUES (?,?,?,?,?)",
                       [(f"{scale_id}-{i}", grade, share, scale_id, i) for i, (grade, share) in enumerate(SCALES[key])])
    db.commit()
    db.close()
    preferences.write_text(json.dumps({"lastSelectedGradeScaleId": f"demo-{scales[0]}"}))
