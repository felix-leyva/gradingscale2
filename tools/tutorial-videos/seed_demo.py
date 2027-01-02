"""Replaces the built-in grade scales of a freshly started app with invented ones."""
import json
import sqlite3

SCALE_NAMES = {
    "es": {"letters": "Calificación con letras", "school": "Mi escuela"},
    "en": {"letters": "Letter grades", "school": "My school"},
    "de": {"letters": "IHK-Schlüssel", "school": "Meine Schule"},
}
SCALES = {
    "letters": [("A+", 0.97), ("A", 0.93), ("A-", 0.90), ("B+", 0.87), ("B", 0.83), ("B-", 0.80), ("C+", 0.77),
                ("C", 0.73), ("C-", 0.70), ("D+", 0.67), ("D", 0.63), ("D-", 0.60), ("F", 0.01)],
    # not linear, as in many schools
    "school": [("A", 0.85), ("B", 0.70), ("C", 0.50), ("D", 0.30), ("E", 0.0)],
}


# German schools grade from 1 (best) to 6: the same two keys, with the thresholds of the school in the videos and,
# for the other scale, the well-known key of the chambers of commerce (IHK)
GERMAN_SCALES = {
    "letters": [("1", 0.92), ("2", 0.81), ("3", 0.67), ("4", 0.50), ("5", 0.30), ("6", 0.0)],
    "school": [("1", 0.85), ("2", 0.70), ("3", 0.50), ("4", 0.30), ("5", 0.20), ("6", 0.0)],
}


# the first-run help of every screen counts as seen, or it would cover the app (CoachMarkScreen)
COACH_MARKS = ["GradeScaleList", "GradeScaleCalculator", "WeightedGradeCalculator", "Evaluations", "Rubrics",
               "Classes", "Import"]


def remove_rubrics(database):
    """For the phone of a colleague who has no rubric yet."""
    db = sqlite3.connect(database)
    db.execute("PRAGMA foreign_keys = ON")
    db.execute("DELETE FROM rubric")
    db.commit()
    db.close()


STUDENTS = {"es": ("3B", ["Ana", "Bruno", "Carla"]), "en": ("9B", ["Amy", "Ben", "Chloe"]),
            "de": ("9b", ["Anna", "Ben", "Clara"])}


def add_class(database, language):
    """One class of three invented students."""
    name, students = STUDENTS[language]
    db = sqlite3.connect(database)
    db.execute("INSERT INTO school_class (id, name) VALUES ('demo-class', ?)", (name,))
    for position, student in enumerate(students):
        db.execute("INSERT INTO student (id, name, sort_key) VALUES (?,?,?)", (f"demo-student-{position}", student, position))
        db.execute("INSERT INTO class_student (class_id, student_id, position) VALUES ('demo-class', ?, ?)",
                   (f"demo-student-{position}", position))
    db.commit()
    db.close()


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
                       [(f"{scale_id}-{i}", grade, share, scale_id, i) for i, (grade, share) in enumerate((GERMAN_SCALES if language == "de" else SCALES)[key])])
    # the example rubric of a new installation uses one of the scales deleted above
    db.execute("UPDATE rubric SET grade_scale_id = ?", (f"demo-{scales[0]}",))
    db.commit()
    db.close()
    preferences.write_text(json.dumps({"lastSelectedGradeScaleId": f"demo-{scales[0]}", "seenCoachMarks": COACH_MARKS}))
