# Світло UA · скріншоти Google Play / App Store

Android APK є на сайті. Публічний Google Play і нативна iOS-збірка не підтверджені.

- **Google Play:** чотири композиції 1080×1920 для кожної з мов UK та EN. Папка `Google-Play/design-proofs` має видиму позначку «не для завантаження»; у `native-review-only` можуть бути архівні/тестові Android знімки, не фінальна збірка.
- **App Store:** три композиції 1206×2622 для UK та EN. `App-Store/design-proofs` — саме дизайн; `native-review-only` — оформлення справжнього архівного iOS-кадру, ще без підтвердження поточної збірки.
- `manifest.json`: джерело, статус, розмір, локаль та SHA‑256 для кожного експорту. `public-reference.json`: публічні джерела, якщо перевірені. Це не матеріали для автоматичного завантаження.
- Перед подачею зняти справжню збірку з демонстраційними даними; перевірити, що дії на екрані відповідають підпису. Для iPad/планшета, де потрібен, зняти окремий UI. Не використовувати екрани Android для iOS.
- [Специфікації App Store](https://developer.apple.com/help/app-store-connect/reference/app-information/screenshot-specifications/) · [Вимоги Google Play](https://support.google.com/googleplay/android-developer/answer/9866151)

iOS / Android are separate. Never upload the design-proof folders. Before submitting, verify the released build, correct platform, review localized text, and document device, version and demo-data provenance.
