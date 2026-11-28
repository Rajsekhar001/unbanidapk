# Security Specification — APEX File Manager (Single Immutable Firebase Admin Key)

## 1. Security Policy
- The Admin Key is **not** written in any Android application source file (`app/src/main/`).
- Only the single immutable Admin Key (`APEX-9F4K-7B2X-M9Q1`) is permitted in Firebase Firestore (`/admin_config/master_key`).
- Creating any other key, or updating/rotating/deleting the key, is strictly prohibited (`allow update, delete: if false;`).

## 2. Firestore Paths & Rules
- **`/admin_config/master_key`**:
  - `allow get: if true;`
  - `allow list: if false;`
  - `allow create:` Allowed only once when `/admin_config/master_key` does not exist AND `request.resource.data.adminKey == 'APEX-9F4K-7B2X-M9Q1'`.
  - `allow update, delete: if false;` (No new key can ever be created or modified).
- **`/app_control/global_state`**:
  - `allow get: if true;`
  - `allow list: if false;`
  - `allow create, update:` Allowed only when `/admin_config/master_key` exists in Firebase AND `request.resource.data.adminKey == get(/databases/$(database)/documents/admin_config/master_key).data.adminKey`.
  - `allow delete: if false;`
