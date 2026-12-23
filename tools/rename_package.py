#!/usr/bin/env python3
"""Rename the app package, for example: python3 tools/rename_package.py com.acme.medapp

Run it from the project root (the folder with settings.gradle.kts) BEFORE you build for Play.
Changing the package changes the app's identity: Android treats it as a NEW app, so the data on
a phone does not carry over. Save a backup file in the old app first, then restore it in the new one.
"""
import os
import re
import sys

OLD = "com.yourname.medreminder"
TEXT_EXT = (".kt", ".kts", ".xml", ".pro", ".json", ".md", ".txt", ".properties")


def main() -> None:
    if len(sys.argv) != 2 or not re.fullmatch(r"[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*){2,}", sys.argv[1]):
        sys.exit("Usage: rename_package.py com.company.appname  (lowercase letters, digits, underscore; 3+ parts)")
    new = sys.argv[1]
    if new == OLD:
        sys.exit("That is already the package name.")
    if not os.path.isfile("settings.gradle.kts"):
        sys.exit("Run this from the project root (next to settings.gradle.kts).")

    # 1. Text inside files.
    changed = 0
    for base, dirs, files in os.walk("."):
        dirs[:] = [d for d in dirs if d not in (".git", ".gradle", "build", ".idea", "tools")]
        for name in files:
            if not name.endswith(TEXT_EXT):
                continue
            path = os.path.join(base, name)
            with open(path, encoding="utf-8") as f:
                text = f.read()
            if OLD in text:
                with open(path, "w", encoding="utf-8", newline="") as f:
                    f.write(text.replace(OLD, new))
                changed += 1

    # 2. Source folders: java/com/yourname/medreminder -> java/<new path>.
    old_path = OLD.replace(".", os.sep)
    new_path = new.replace(".", os.sep)
    moved = 0
    for root in ("app/src/main/java", "app/src/test/java", "app/src/androidTest/java"):
        full = os.path.join(root, old_path)
        if not os.path.isdir(full):
            continue
        target = os.path.join(root, new_path)
        os.makedirs(os.path.dirname(target), exist_ok=True)
        os.rename(full, target)
        moved += 1
        # Remove the emptied parent folders (for example com/yourname).
        parent = os.path.dirname(full)
        while os.path.normpath(parent) != os.path.normpath(root):
            try:
                os.rmdir(parent)
            except OSError:
                break
            parent = os.path.dirname(parent)

    # 3. Saved database schemas live in a folder named after the database class.
    schemas = "app/schemas"
    if os.path.isdir(schemas):
        for name in os.listdir(schemas):
            if name.startswith(OLD):
                os.rename(os.path.join(schemas, name), os.path.join(schemas, name.replace(OLD, new, 1)))

    print(f"Done: {changed} files edited, {moved} source folders moved. New package: {new}")
    print("Now: Android Studio > File > Sync Project, then Build > Clean Project.")


if __name__ == "__main__":
    main()
