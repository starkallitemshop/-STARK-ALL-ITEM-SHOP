# -STARK-ALL-ITEM-SHOP
Native Android Shopping App
## Publish Checklist (v21)
- [x] App name STARK, STARK logo, rupee symbol, delivery within 7 km, Cash on Delivery
- [x] Home/Cart/History/Referral/Settings/Admin/Wishlist code-path audit and Gradle build
- [x] Privacy Policy, Terms, Data Safety and account deletion request in Settings
- [ ] Install APK on a real phone and test login, order, location sharing, notifications
- [ ] Review and deploy firestore.rules in Firebase Console, then re-test every flow
- [ ] For Play Store: signed release AAB, store listing, privacy policy URL, data safety form
## Firestore Rules Audit
Recommended rules are in firestore.rules (not deployed automatically, to avoid breaking the live app). Summary: signed-in users read products/settings; only admin romeosarkar2000@gmail.com writes products/settings/delivery location; customers create/read only their own orders; admin reads/updates all orders, users, referrals and records; request collections can be created by signed-in users and read by admin. Deploy from Firebase Console > Firestore > Rules, then test customer and admin flows.
