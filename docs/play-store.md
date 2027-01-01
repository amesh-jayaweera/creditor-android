# Google Play release checklist

## Before the first upload
- [ ] Decide the application ID in `app/build.gradle`. It can never change after publishing.
- [ ] Fill in the [brackets] in `privacy-policy.md` and put it on a public web page.
- [ ] Finish `google-drive-setup.md`, including the Play signing key.
- [ ] Android Studio > Build > Generate Signed App Bundle. Create an upload key and **back it up somewhere safe**.
- [ ] Try the *release* build on a real phone: add a loan, pay, send a reminder, back up, restore.

## Play Console forms
- **App category:** Business (or Finance).
- **Financial features declaration:** required. Describe it as record keeping for lenders. The app doesn't offer, arrange or advertise loans.
- **Data safety:** the developer collects nothing and shares nothing. Backups go to the user's own Google Drive when they choose to link it. Check Google's current definitions as you fill it in.
- **App access:** no account needed. App lock is off by default, so reviewers can open everything.
- **Permissions:** no SMS, storage, contacts or location, so no permission declaration form.
- **Closed test:** personal accounts created after 13 November 2023 need 12 testers opted in for 14 days in a row.

## Listing text
**Title:** Creditor: Loan Book & Reminders

**Short description:** Track loans, installments and payments, and remind customers by SMS.

**Full description:**
Creditor is a simple loan book for small lenders and shops that give credit.

- Add a loan and get every due date worked out: daily, weekly or monthly
- Record full, part or extra payments, and remove one if you make a mistake
- See who is due today, who is late, and how much is still to collect
- Send reminders in your own words from your phone's SMS app
- Lock the app with your fingerprint, face or phone PIN
- Back up to your own Google Drive every day and restore on a new phone
- Works offline, on phones and tablets, in light and dark mode

Creditor is for record keeping only. It does not offer, arrange or advertise loans.

**You still need:** a 512 x 512 icon, a 1024 x 500 feature graphic, and at least two phone screenshots. Use made-up customers in them.
