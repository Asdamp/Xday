#!/usr/bin/env python3
"""Google Play helpers used by the CI workflows.

  play_publish.py next-version-code --key service_account.json
      Prints the highest versionCode ever uploaded, plus one.

  play_publish.py promote --key service_account.json --notes distribution/whatsnew
      Copies the latest completed beta release to the production track as a draft,
      with the release notes in <notes>/whatsnew-<lang>. A draft is never sent for
      review: roll it out from the Play Console.

Needs: pip install google-api-python-client google-auth
"""
import argparse
import pathlib

from google.oauth2 import service_account
from googleapiclient.discovery import build

PACKAGE = "com.asdamp.x_day"


def service(key):
    creds = service_account.Credentials.from_service_account_file(
        key, scopes=["https://www.googleapis.com/auth/androidpublisher"])
    return build("androidpublisher", "v3", credentials=creds, cache_discovery=False)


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
        notes = [
            {"language": f.name.removeprefix("whatsnew-"), "text": f.read_text().strip()}
            for f in sorted(pathlib.Path(notes_dir).glob("whatsnew-*"))
        ]
        release = {
            "name": latest.get("name", latest["versionCodes"][0]),
            "versionCodes": latest["versionCodes"],
            "status": "draft",
            "releaseNotes": notes,
        }
        edits.tracks().update(
            packageName=PACKAGE, editId=edit_id, track="production",
            body={"track": "production", "releases": [release]}).execute()
        edits.commit(packageName=PACKAGE, editId=edit_id).execute()
        print(f"Production draft: {release['name']} {release['versionCodes']}")
    except BaseException:
        edits.delete(packageName=PACKAGE, editId=edit_id).execute()
        raise


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("command", choices=["next-version-code", "promote"])
    parser.add_argument("--key", required=True)
    parser.add_argument("--notes", default="distribution/whatsnew")
    parser.add_argument("--from-track", default="beta")
    args = parser.parse_args()
    s = service(args.key)
    if args.command == "next-version-code":
        print(next_version_code(s))
    else:
        promote(s, args.notes, args.from_track)


if __name__ == "__main__":
    main()
