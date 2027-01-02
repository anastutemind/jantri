"""Puts the phone pictures in store/phone on the app's Google Play page, in the order of their names.

'check' only says what the page shows now. 'replace' first keeps a copy of the pictures it takes down.
Uses only Python's own library, like play_upload.py, whose calls and refusals it shares.
"""
import importlib.util
import json
import os
import pathlib
import struct
import sys
import urllib.error
import urllib.request

here = pathlib.Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location("play_upload", here / "play_upload.py")
play = importlib.util.module_from_spec(spec)
spec.loader.exec_module(play)
call, Refused = play.call, play.Refused

KIND = "phoneScreenshots"
OTHERS = ("sevenInchScreenshots", "tenInchScreenshots", "featureGraphic", "icon")


def size(data):
    """Width and height of a JPEG, read from its own frame header."""
    if data[:2] != b"\xff\xd8":
        raise Refused("Every picture must be a JPEG.")
    at = 2
    while at + 9 < len(data):
        if data[at] != 0xFF:
            break
        mark, length = data[at + 1], struct.unpack(">H", data[at + 2:at + 4])[0]
        if 0xC0 <= mark <= 0xCF and mark not in (0xC4, 0xC8, 0xCC):
            height, width = struct.unpack(">HH", data[at + 5:at + 9])
            return width, height
        at += 2 + length
    raise Refused("A picture's size could not be read.")


def ready(folder):
    """The pictures to send, checked against what Google Play takes."""
    files = sorted(pathlib.Path(folder).glob("*.jpg"))
    if not 2 <= len(files) <= 8:
        raise Refused(f"Google Play takes 2 to 8 phone pictures, and there are {len(files)}.")
    found = []
    for file in files:
        data = file.read_bytes()
        width, height = size(data)
        if len(data) > 8_000_000 or min(width, height) < 320 or max(width, height) > 3840 or max(width, height) > 2 * min(width, height):
            raise Refused(f"{file.name} is {width} x {height}, {len(data)} bytes, which Google Play does not take.")
        found.append((file.name, data))
    return found


def send(path, token, data):
    request = urllib.request.Request(
        play.HOST + "/upload" + path + "?uploadType=media", data=data, method="POST",
        headers={"Authorization": f"Bearer {token}", "Content-Type": "image/jpeg"},
    )
    try:
        with urllib.request.urlopen(request, timeout=300) as answer:
            return json.loads(answer.read())["image"]
    except urllib.error.HTTPError as error:
        raise Refused(f"Google Play answered {error.code}: {error.read().decode(errors='replace')[:400]}") from None


def keep(images, folder):
    """Copies of the pictures on the page now, so that they can be put back."""
    folder = pathlib.Path(folder)
    folder.mkdir(parents=True, exist_ok=True)
    for number, image in enumerate(images, 1):
        with urllib.request.urlopen(image["url"] + "=s0", timeout=120) as answer:
            data = answer.read()
        kind = "png" if data[:4] == b"\x89PNG" else "jpg"
        (folder / f"{number}.{kind}").write_bytes(data)


def main(env):
    action, token = env["ACTION"], env["PLAY_ACCESS_TOKEN"]
    if action not in ("check", "replace"):
        raise Refused(f"Unknown action '{action}'.")
    pictures = ready(env["PICTURES"])
    app = f"/androidpublisher/v3/applications/{env['PACKAGE']}/edits"
    edit = call("POST", app, token, {})["id"]
    committed = False
    try:
        main_language = call("GET", f"{app}/{edit}/details", token)["defaultLanguage"]
        languages = [x["language"] for x in call("GET", f"{app}/{edit}/listings", token).get("listings", [])]
        now = {}
        for language in languages:
            for kind in (KIND, *OTHERS):
                found = call("GET", f"{app}/{edit}/listings/{language}/{kind}", token).get("images", [])
                now[language, kind] = found
                print(f"{language}{' (main)' if language == main_language else ''} {kind}: {len(found)}")
                for image in found:
                    print(f"  {image['url']}")
        if action == "check":
            return f"{len(pictures)} pictures are ready. Nothing on the page was changed."

        # A language with phone pictures of its own would go on showing the old ones.
        places = [x for x in languages if x == main_language or now[x, KIND]]
        for language in places:
            keep(now[language, KIND], pathlib.Path(env["KEEP"]) / language)
            path = f"{app}/{edit}/listings/{language}/{KIND}"
            call("DELETE", path, token)
            for name, data in pictures:
                print(f"{language}: {name} {send(path, token, data)['sha256'][:12]}")
            if len(call("GET", path, token).get("images", [])) != len(pictures):
                raise Refused("Google Play does not show every picture that was sent.")
        call("POST", f"{app}/{edit}:validate", token)
        try:
            call("POST", f"{app}/{edit}:commit?changesInReviewBehavior=ERROR_IF_IN_REVIEW", token)
        except (urllib.error.URLError, TimeoutError) as error:
            committed = True  # it may have gone through, so leave the edit alone
            raise Refused(f"No answer to the last step ({error}). Look in Play Console before trying again.") from None
        committed = True
        return f"Google Play took {len(pictures)} phone pictures for {', '.join(places)}."
    finally:
        if not committed:
            try:
                call("DELETE", f"{app}/{edit}", token)
            except (Refused, OSError):
                pass  # an unfinished edit changes nothing and expires by itself


if __name__ == "__main__":
    try:
        result = main(os.environ)
    except (Refused, OSError) as error:
        sys.exit(f"::error::{str(error).replace(chr(10), ' ')}")
    print(result)
    if os.environ.get("GITHUB_STEP_SUMMARY"):
        with open(os.environ["GITHUB_STEP_SUMMARY"], "a") as summary:
            summary.write(result + "\n")
