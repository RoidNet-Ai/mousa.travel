#!/usr/bin/env python3
"""Google Play API tool for com.mousa.travel only.

Modes:
  inventory  read-only edit, then delete it (nothing sent)
  publish    data safety + bundle + listings + images + production + explicit send
  verify     independent read-back in a fresh edit, then delete it
  send       data safety + exact match check + validate + explicit send only
             (never uploads a bundle, never deletes/uploads images)
Secrets come from CI env only and are never printed.
"""
import csv
import glob
import json
import os
import sys

PKG = "com.mousa.travel"
PB = "https://androidpublisher.googleapis.com/androidpublisher/v3/applications"
UP = "https://androidpublisher.googleapis.com/upload/androidpublisher/v3/applications"
VERSION_CODE = 9003
VERSION_NAME = "2.0.0"

LISTINGS = {
    "en-US": {
        "title": "Travel Checklist",
        "shortDescription": "Pack step by step and do not forget anything important.",
        "fullDescription": (
            "Travel Checklist helps you pack your bag step by step, in simple words.\n\n"
            "HOW IT WORKS\n"
            "1. Choose your trip type: beach, city, family or work.\n"
            "2. Open the checklist: documents, clothes, care, tech and bag items.\n"
            "3. Tap each item when it is in your bag.\n"
            "4. Check the Ready screen to see what is still missing.\n\n"
            "YOUR OWN ITEMS\n"
            "Add anything special to My items. You can edit or delete your items at any time.\n\n"
            "SIMPLE AND PRIVATE\n"
            "The app works without internet. It has no ads and no account, "
            "and it collects no data. Your list is saved only on your phone.\n\n"
            "English and Arabic are included. Big clear text makes it easy to use.\n\n"
            "Privacy policy: https://roidnet.com/links/app-privacy.html\n"
            "Terms of Use: https://roidnet.com/links/app-terms.html"
        ),
        "video": "",
    },
    "ar": {
        "title": "قائمة السفر والتجهيز",
        "shortDescription": "جهّز حقيبتك خطوة بخطوة ولا تنسَ شيئًا مهمًا.",
        "fullDescription": (
            "يساعدك تطبيق قائمة السفر على تجهيز حقيبتك خطوة بخطوة وبكلمات بسيطة.\n\n"
            "كيف يعمل\n"
            "1. اختر نوع الرحلة: شاطئ أو مدينة أو عائلية أو عمل.\n"
            "2. افتح القائمة: الأوراق والملابس والعناية والأجهزة وأغراض الحقيبة.\n"
            "3. اضغط على كل غرض عندما تضعه في الحقيبة.\n"
            "4. افتح شاشة الجاهزية لترى ما زال ينقصك.\n\n"
            "أغراضك الخاصة\n"
            "أضف أي شيء خاص في قسم أغراضي، ويمكنك تعديله أو حذفه في أي وقت.\n\n"
            "بسيط وخاص\n"
            "يعمل التطبيق دون إنترنت، بلا إعلانات وبلا حساب، ولا يجمع أي بيانات. "
            "قائمتك محفوظة على هاتفك فقط.\n\n"
            "العربية والإنجليزية متوفرتان، والنص كبير وواضح.\n\n"
            "سياسة الخصوصية: https://roidnet.com/links/app-privacy.html\n"
            "شروط الاستخدام: https://roidnet.com/links/app-terms.html"
        ),
        "video": "",
    },
}
RELEASE_NOTES = [
    {"language": "en-US", "text": "✈️ A simple new Travel Checklist\n🧳 Pack step by step\n✓ Check items as you pack\n🔒 Works offline, no data collected"},
    {"language": "ar", "text": "✈️ قائمة سفر جديدة وبسيطة\n🧳 جهّز حقيبتك خطوة بخطوة\n✓ علّم على الأغراض عند تجهيزها\n🔒 يعمل دون إنترنت ولا يجمع بيانات"},
]


def session():
    from google.oauth2 import service_account
    from google.auth.transport.requests import AuthorizedSession
    info = json.loads(os.environ["PLAY_SA_JSON"])
    creds = service_account.Credentials.from_service_account_info(
        info, scopes=["https://www.googleapis.com/auth/androidpublisher"])
    return AuthorizedSession(creds)


def req(s, method, url, body=None, data=None, ctype=None):
    headers = {"Content-Type": ctype} if ctype else None
    r = s.request(method, url, json=body, data=data, headers=headers, timeout=180)
    try:
        d = r.json() if r.text else {}
    except Exception:
        d = {"raw": r.text[:800]}
    if r.status_code == 429:
        print("HARD STOP 429 Play rate limit", flush=True)
        os._exit(2)
    return r.status_code, d


def must(label, status, data, ok=(200, 201, 204)):
    print(label, status, json.dumps(data, ensure_ascii=False)[:900], flush=True)
    if status not in ok:
        raise SystemExit(f"FAILED {label} status={status}")
    return data


def read_state(s, label):
    st, ed = req(s, "POST", f"{PB}/{PKG}/edits", {})
    must(label + " EDIT_CREATE", st, {"id": ed.get("id")})
    eid = ed["id"]
    try:
        st, det = req(s, "GET", f"{PB}/{PKG}/edits/{eid}/details")
        print(label, "DETAILS", st, json.dumps(det, ensure_ascii=False)[:900])
        st, lst = req(s, "GET", f"{PB}/{PKG}/edits/{eid}/listings")
        for item in lst.get("listings", []):
            print(label, "LISTING", item.get("language"),
                  "title=", item.get("title"),
                  "short_len=", len(item.get("shortDescription") or ""),
                  "full_len=", len(item.get("fullDescription") or ""))
            lang = item.get("language")
            for itype in ("icon", "featureGraphic", "phoneScreenshots"):
                st2, imgs = req(s, "GET",
                                f"{PB}/{PKG}/edits/{eid}/listings/{lang}/{itype}")
                print(label, "IMAGES", lang, itype, st2,
                      len(imgs.get("images", [])) if isinstance(imgs, dict) else imgs)
        st, tr = req(s, "GET", f"{PB}/{PKG}/edits/{eid}/tracks")
        print(label, "TRACKS", st, json.dumps(tr, ensure_ascii=False)[:2000])
        st, bun = req(s, "GET", f"{PB}/{PKG}/edits/{eid}/bundles")
        codes = [b.get("versionCode") for b in bun.get("bundles", [])]
        print(label, "BUNDLES", st, "count=", len(codes), "max=", max(codes) if codes else None,
              "has9003=", VERSION_CODE in codes)
        return det, lst, tr
    finally:
        st, d = req(s, "DELETE", f"{PB}/{PKG}/edits/{eid}")
        print(label, "EDIT_DELETED", st)


def validate_data_safety(path):
    rows = list(csv.reader(open(path, encoding="utf-8")))
    assert rows[0][0].startswith("Question ID"), "bad header"
    answers = {(r[0], r[1]): r[2] for r in rows[1:] if len(r) > 2}
    assert answers.get(("PSL_DATA_COLLECTION_COLLECTS_PERSONAL_DATA", "")) == "false"
    true_rows = [k for k, v in answers.items() if v == "true"]
    # No data collected: Google rejects account/deletion answers in this
    # state (400 "You cannot answer ..."), so no row may be true.
    assert true_rows == [], true_rows
    blank_ephemeral = [r for r in rows[1:] if len(r) > 2 and "EPHEMERAL" in r[0] and r[2] == ""
                       and answers.get((r[0].replace("_EPHEMERAL", ""), r[1])) == "true"]
    print("DS_STRUCTURAL_OK rows=", len(rows) - 1, "true_rows=", true_rows,
          "blank_ephemeral_selected=", len(blank_ephemeral))
    return open(path, encoding="utf-8").read()


def publish(s):
    # 1) Data Safety (write-only API; 204 is the evidence)
    csv_text = validate_data_safety("store/data-safety.csv")
    st, d = req(s, "POST", f"{PB}/{PKG}/dataSafety", {"safetyLabels": csv_text})
    must("DATA_SAFETY_POST", st, d, ok=(204, 200))

    # 2) Edit: bundle, listings, images, details, production track
    st, ed = req(s, "POST", f"{PB}/{PKG}/edits", {})
    must("EDIT_CREATE", st, {"id": ed.get("id")})
    eid = ed["id"]
    aabs = glob.glob("app/build/outputs/bundle/release/*.aab")
    assert aabs, "no AAB found"
    with open(aabs[0], "rb") as f:
        data = f.read()
    print("AAB", aabs[0], len(data), "bytes")
    st, d = req(s, "POST", f"{UP}/{PKG}/edits/{eid}/bundles?uploadType=media",
                data=data, ctype="application/octet-stream")
    print("BUNDLE_UPLOAD", st, json.dumps(d)[:600])
    if st >= 400:
        # A previous uncommitted edit may already have registered 9002.
        print("BUNDLE_UPLOAD_RETRY_NOTE continuing; track put will prove 9002 usable")
    else:
        assert d.get("versionCode") == VERSION_CODE, d

    st, det = req(s, "GET", f"{PB}/{PKG}/edits/{eid}/details")
    print("DETAILS_BEFORE", st, json.dumps(det, ensure_ascii=False)[:600])
    new_det = {
        "contactEmail": "info@roidnet.com",
        "contactPhone": "+905510185488",
        "contactWebsite": "https://roidnet.com",
        "defaultLanguage": det.get("defaultLanguage") or "en-US",
    }
    st, d = req(s, "PUT", f"{PB}/{PKG}/edits/{eid}/details", new_det)
    must("DETAILS_PUT", st, d)

    for lang, listing in LISTINGS.items():
        body = dict(listing)
        body["language"] = lang
        st, d = req(s, "PUT", f"{PB}/{PKG}/edits/{eid}/listings/{lang}", body)
        must(f"LISTING_PUT {lang}", st, {"language": d.get("language"), "title": d.get("title")})
        shots = sorted(glob.glob(f"store/screenshots/{lang}/*.png"))
        assert len(shots) == 8, (lang, shots)
        images = [("icon", "store/icon-512.png"),
                  ("featureGraphic", "store/feature-1024x500.png")]
        images += [("phoneScreenshots", p) for p in shots]
        for itype in ("icon", "featureGraphic", "phoneScreenshots"):
            st, d = req(s, "DELETE", f"{PB}/{PKG}/edits/{eid}/listings/{lang}/{itype}")
            print(f"IMAGES_DELETE {lang} {itype}", st)
        for itype, path in images:
            with open(path, "rb") as f:
                img = f.read()
            st, d = req(s, "POST",
                        f"{UP}/{PKG}/edits/{eid}/listings/{lang}/{itype}?uploadType=media",
                        data=img, ctype="image/png")
            must(f"IMAGE_UPLOAD {lang} {itype} {os.path.basename(path)}", st,
                 {"id": (d.get("image") or {}).get("id")})

    track = {"track": "production", "releases": [{
        "name": VERSION_NAME,
        "versionCodes": [str(VERSION_CODE)],
        "status": "completed",
        "releaseNotes": RELEASE_NOTES,
    }]}
    st, d = req(s, "PUT", f"{PB}/{PKG}/edits/{eid}/tracks/production", track)
    must("TRACK_PUT production", st, d)

    st, d = req(s, "POST", f"{PB}/{PKG}/edits/{eid}:validate", {})
    print("EDIT_VALIDATE", st, json.dumps(d, ensure_ascii=False)[:1200])

    # 3) Explicit send for review
    st, d = req(s, "POST",
                f"{PB}/{PKG}/edits/{eid}:commit?changesNotSentForReview=false", {})
    print("EDIT_COMMIT_SEND", st, json.dumps(d, ensure_ascii=False)[:1600])
    if st < 400:
        print("SENT_FOR_REVIEW explicit changesNotSentForReview=false commit_status=", st)
        return
    # Google refused automatic send (removed app / console declarations).
    # Save everything with changesNotSentForReview=true so nothing is lost,
    # then try once more to send the saved changes from a fresh edit.
    print("SEND_REFUSED_BY_GOOGLE saving with changesNotSentForReview=true")
    st2, d2 = req(s, "POST",
                  f"{PB}/{PKG}/edits/{eid}:commit?changesNotSentForReview=true", {})
    print("EDIT_COMMIT_SAVE", st2, json.dumps(d2, ensure_ascii=False)[:1200])
    if st2 >= 400:
        raise SystemExit(f"COMMIT_SAVE_FAILED status={st2} body={json.dumps(d2)[:1200]}")
    st3, ed3 = req(s, "POST", f"{PB}/{PKG}/edits", {})
    print("RETRY_EDIT_CREATE", st3)
    if st3 < 400:
        eid3 = ed3["id"]
        st4, d4 = req(s, "POST",
                      f"{PB}/{PKG}/edits/{eid3}:commit?changesNotSentForReview=false", {})
        print("RETRY_COMMIT_SEND", st4, json.dumps(d4, ensure_ascii=False)[:1600])
        if st4 < 400:
            print("SENT_FOR_REVIEW retry explicit commit_status=", st4)
            return
        req(s, "DELETE", f"{PB}/{PKG}/edits/{eid3}")
    print("NOT_SENT_CONSOLE_REQUIRED saved_not_sent=true "
          "google_error=Changes cannot be sent for review automatically")


EXPECTED_CONTACT = {
    "contactEmail": "info@roidnet.com",
    "contactPhone": "+905510185488",
    "contactWebsite": "https://roidnet.com",
}


def check_exact_state(s, eid, label):
    """Assert saved Play state exactly matches repo source. Returns problems."""
    problems = []
    st, det = req(s, "GET", f"{PB}/{PKG}/edits/{eid}/details")
    print(label, "DETAILS", st, json.dumps(det, ensure_ascii=False)[:600])
    for k, v in EXPECTED_CONTACT.items():
        if det.get(k) != v:
            problems.append(f"contact {k}={det.get(k)!r} expected {v!r}")
    st, lst = req(s, "GET", f"{PB}/{PKG}/edits/{eid}/listings")
    by_lang = {i.get("language"): i for i in lst.get("listings", [])}
    print(label, "LISTING_LANGS", st, sorted(by_lang))
    for lang, exp in LISTINGS.items():
        got = by_lang.get(lang) or {}
        for field in ("title", "shortDescription", "fullDescription"):
            ok = (got.get(field) or "") == exp[field]
            print(label, "MATCH", lang, field, ok,
                  "len", len(got.get(field) or ""), len(exp[field]))
            if not ok:
                problems.append(f"listing {lang} {field} mismatch")
        for itype, want in (("icon", 1), ("featureGraphic", 1),
                            ("phoneScreenshots", 8)):
            st2, imgs = req(s, "GET",
                            f"{PB}/{PKG}/edits/{eid}/listings/{lang}/{itype}")
            n = len(imgs.get("images", [])) if isinstance(imgs, dict) else -1
            print(label, "IMAGES", lang, itype, st2, n, "expected", want)
            if st2 >= 400 or n != want:
                problems.append(f"images {lang} {itype}={n} expected {want}")
    st, tr = req(s, "GET", f"{PB}/{PKG}/edits/{eid}/tracks")
    prod = [x for x in tr.get("tracks", []) if x.get("track") == "production"]
    rel = (prod[0].get("releases") or [{}])[0] if prod else {}
    print(label, "PRODUCTION", st, json.dumps(rel, ensure_ascii=False)[:1200])
    if rel.get("name") != VERSION_NAME:
        problems.append(f"production name={rel.get('name')!r}")
    if [str(c) for c in rel.get("versionCodes", [])] != [str(VERSION_CODE)]:
        problems.append(f"production versionCodes={rel.get('versionCodes')!r}")
    notes = {n.get("language"): n.get("text") for n in rel.get("releaseNotes", [])}
    for n in RELEASE_NOTES:
        if notes.get(n["language"]) != n["text"]:
            problems.append(f"releaseNotes {n['language']} mismatch")
    print(label, "RELEASE_NOTES_MATCH", not any(
        p.startswith("releaseNotes") for p in problems), sorted(notes))
    st, bun = req(s, "GET", f"{PB}/{PKG}/edits/{eid}/bundles")
    codes = [b.get("versionCode") for b in bun.get("bundles", [])]
    print(label, "BUNDLES", st, codes, "has9003", VERSION_CODE in codes)
    if VERSION_CODE not in codes:
        problems.append("bundle 9003 missing")
    return problems


def send_only(s):
    # Guard: this mode must never re-upload bundle/images (the 2026-12-30
    # full-publish retry failed mid image upload). It only reads, validates
    # and commits the already-saved changes explicitly for review.
    csv_text = validate_data_safety("store/data-safety.csv")
    st, d = req(s, "POST", f"{PB}/{PKG}/dataSafety", {"safetyLabels": csv_text})
    must("DATA_SAFETY_POST", st, d, ok=(204, 200))
    print("DATA_SAFETY_OK no-data-collected (write-only, no read-back claimed)")

    st, ed = req(s, "POST", f"{PB}/{PKG}/edits", {})
    must("SEND_EDIT_CREATE", st, {"id": ed.get("id")})
    eid = ed["id"]
    problems = check_exact_state(s, eid, "SEND_CHECK")
    if problems:
        print("MATCH_PROBLEMS", json.dumps(problems, ensure_ascii=False))
        req(s, "DELETE", f"{PB}/{PKG}/edits/{eid}")
        raise SystemExit("MATCH_FAILED not sending: " + "; ".join(problems))
    print("MATCH_OK name/short/full AR+EN, icon/feature/8 screenshots each, "
          "contact, release notes, production 2.0.0/9003")

    st, d = req(s, "POST", f"{PB}/{PKG}/edits/{eid}:validate", {})
    print("EDIT_VALIDATE", st, json.dumps(d, ensure_ascii=False)[:1600])
    if st >= 400:
        req(s, "DELETE", f"{PB}/{PKG}/edits/{eid}")
        raise SystemExit(f"VALIDATE_FAILED status={st}")

    st, d = req(s, "POST",
                f"{PB}/{PKG}/edits/{eid}:commit?changesNotSentForReview=false", {})
    print("EDIT_COMMIT_SEND", st, json.dumps(d, ensure_ascii=False)[:2000])
    if st >= 400:
        # Do not save with changesNotSentForReview=true and do not claim sent.
        req(s, "DELETE", f"{PB}/{PKG}/edits/{eid}")
        print("NOT_SENT google_refused_explicit_send=true")
        raise SystemExit(f"SEND_REFUSED status={st} body={json.dumps(d, ensure_ascii=False)[:1600]}")
    print("SENT_FOR_REVIEW explicit changesNotSentForReview=false commit_status=", st)
    # Independent read-back in a fresh edit.
    st, ed2 = req(s, "POST", f"{PB}/{PKG}/edits", {})
    must("READBACK_EDIT_CREATE", st, {"id": ed2.get("id")})
    eid2 = ed2["id"]
    try:
        problems = check_exact_state(s, eid2, "READBACK")
    finally:
        req(s, "DELETE", f"{PB}/{PKG}/edits/{eid2}")
    if problems:
        raise SystemExit("READBACK_MISMATCH " + "; ".join(problems))
    print("READBACK_OK production 2.0.0/9003 listings images contact notes exact")


def main():
    mode = sys.argv[1] if len(sys.argv) > 1 else "inventory"
    print("PACKAGE", PKG, "MODE", mode)
    s = session()
    if mode == "inventory":
        read_state(s, "INVENTORY")
    elif mode == "verify":
        read_state(s, "VERIFY")
    elif mode == "publish":
        publish(s)
    elif mode == "send":
        send_only(s)
    else:
        raise SystemExit("unknown mode " + mode)


if __name__ == "__main__":
    main()
