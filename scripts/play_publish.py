#!/usr/bin/env python3
"""Google Play helpers used by the CI workflows.

  play_publish.py next-version-code --key service_account.json
      Prints the highest versionCode ever uploaded, plus one.

  play_publish.py upload --key service_account.json --aab app.aab --track beta \
      --name "2.0 (54)" --notes distribution/whatsnew
      Uploads the bundle and rolls it out to 100% of the track.

  play_publish.py promote --key service_account.json --notes distribution/whatsnew
      Copies the latest completed beta release to the production track as a draft,
      with the release notes in <notes>/whatsnew-<lang>. A draft is never sent for
      review: roll it out from the Play Console.

Needs: pip install google-api-python-client google-auth
"""
import argparse
import pathlib

from googleapiclient.errors import HttpError
from googleapiclient.http import MediaFileUpload

from google.oauth2 import service_account
from googleapiclient.discovery import build

PACKAGE = "com.asdamp.x_day"


def service(key):
    creds = service_account.Credentials.from_service_account_file(
        key, scopes=["https://www.googleapis.com/auth/androidpublisher"])
    return build("androidpublisher", "v3", credentials=creds, cache_discovery=False)


def commit(edits, edit_id):
    """Commits the edit, whichever review mode the app is in.

    Play accepts changesNotSentForReview only while changes are not sent for review
    automatically (for example after a rejection), and refuses it otherwise.
    """
    try:
        edits.commit(packageName=PACKAGE, editId=edit_id).execute()
    except HttpError as e:
        if "changesNotSentForReview" not in str(e):
            raise
        edits.commit(packageName=PACKAGE, editId=edit_id,
                     changesNotSentForReview=True).execute()
        print("Committed; send the changes for review from the Play Console")


def release_notes(notes_dir):
    return [
        {"language": f.name.removeprefix("whatsnew-"), "text": f.read_text().strip()}
        for f in sorted(pathlib.Path(notes_dir).glob("whatsnew-*"))
    ]


def upload(s, aab, track, name, notes_dir):
    edits = s.edits()
    edit_id = edits.insert(packageName=PACKAGE, body={}).execute()["id"]
    try:
        bundle = edits.bundles().upload(
            packageName=PACKAGE, editId=edit_id,
            media_body=MediaFileUpload(aab, mimetype="application/octet-stream",
                                       resumable=True)).execute()
        code = str(bundle["versionCode"])
        release = {"name": name or code, "versionCodes": [code], "status": "completed",
                   "releaseNotes": release_notes(notes_dir)}
        edits.tracks().update(
            packageName=PACKAGE, editId=edit_id, track=track,
            body={"track": track, "releases": [release]}).execute()
        commit(edits, edit_id)
        print(f"{track}: {release['name']} [{code}]")
    except BaseException:
        edits.delete(packageName=PACKAGE, editId=edit_id).execute()
        raise


def next_version_code(s):
    edits = s.edits()
    edit_id = edits.insert(packageName=PACKAGE, body={}).execute()["id"]
    try:
        bundles = edits.bundles().list(packageName=PACKAGE, editId=edit_id).execute()
        apks = edits.apks().list(packageName=PACKAGE, editId=edit_id).execute()
        codes = [b["versionCode"] for b in bundles.get("bundles", [])]
        codes += [a["versionCode"] for a in apks.get("apks", [])]
        return max(codes, default=0) + 1
    finally:
        edits.delete(packageName=PACKAGE, editId=edit_id).execute()


def promote(s, notes_dir, source_track):
    edits = s.edits()
    edit_id = edits.insert(packageName=PACKAGE, body={}).execute()["id"]
    try:
        track = edits.tracks().get(
            packageName=PACKAGE, editId=edit_id, track=source_track).execute()
        completed = [r for r in track.get("releases", []) if r["status"] == "completed"]
        if not completed:
            raise SystemExit(f"No completed release on the {source_track} track")
        latest = max(completed, key=lambda r: max(int(c) for c in r["versionCodes"]))
        notes = release_notes(notes_dir)
        release = {
            "name": latest.get("name", latest["versionCodes"][0]),
            "versionCodes": latest["versionCodes"],
            "status": "draft",
            "releaseNotes": notes,
        }
        edits.tracks().update(
            packageName=PACKAGE, editId=edit_id, track="production",
            body={"track": "production", "releases": [release]}).execute()
        commit(edits, edit_id)
        print(f"Production draft: {release['name']} {release['versionCodes']}")
    except BaseException:
        edits.delete(packageName=PACKAGE, editId=edit_id).execute()
        raise


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("command", choices=["next-version-code", "upload", "promote"])
    parser.add_argument("--key", required=True)
    parser.add_argument("--notes", default="distribution/whatsnew")
    parser.add_argument("--from-track", default="beta")
    parser.add_argument("--aab")
    parser.add_argument("--track", default="beta")
    parser.add_argument("--name")
    args = parser.parse_args()
    s = service(args.key)
    if args.command == "next-version-code":
        print(next_version_code(s))
    elif args.command == "upload":
        upload(s, args.aab, args.track, args.name, args.notes)
    else:
        promote(s, args.notes, args.from_track)


if __name__ == "__main__":
    main()
