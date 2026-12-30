# Travel Checklist (com.mousa.travel)

Simple offline packing checklist. Zero permissions, no ads, no account,
no data collection. English and Arabic, Latin digits, double-back-to-exit
on home with a CI guard (`tools/guard.py`).

Replacement app for the removed `com.mousa.travel` record, signed with the
owner unified upload key after the approved upload-key reset (2026-12-30).

Privacy policy: https://roidnet.com/links/app-privacy.html
Terms: https://roidnet.com/links/app-terms.html

Workflows (API/CI only):
- `play_inventory.yml` read-only Play state / independent verify
- `build_emulator.yml` signed release build + emulator proof + screenshots
- `play_publish.yml` Data Safety + listing/images + production + explicit send
