# SubSave

Track subscriptions, spending, and renewal dates. A password library checks the password, Spring Boot keeps track of the signed-in account in a session, and `JdbcClient` reads and writes that account’s subscriptions in MySQL.

[Team contributions and presentation roles](docs/member-contributions.md)

## Run locally

Requires Java 21, Node.js 24, npm 11+, and MySQL at `localhost:3306`.

In Workbench, select the `subsave` schema and apply any missing SQL files in [database/migrations](database/migrations) in numeric order. Copy [mysql.properties.example](backend/mysql.properties.example) to `backend/mysql.properties` and fill in your MySQL login. Git ignores that file.

If you already ran migrations 001 and 002, run only [003](database/migrations/003_account_profiles.sql). Your old accounts and subscriptions stay in MySQL. Register a new test account with a new email for the demo, since an old password needs a reset before it can be used with the new login. Restarting Spring ends active sessions, so sign in again after each restart.

Start Spring in one terminal from the project root.

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

Start React in a second terminal from the project root, then open the URL Vite prints.

```sh
npm ci
npm run dev
```

## Try the account flow

1. Register an account with a test email. Add a subscription and refresh. The account and subscription should still be visible.
2. Edit the price and refresh again. Confirm the new price is still there.
3. Log out. Try a wrong password, then sign in with the correct one.
4. In a private window, register a second test account. Confirm it starts with an empty list while the first account keeps its own list.
5. From Your account, change your password. Verify the old password fails and the new password works. Delete the subscription and refresh to confirm it stays deleted.

## View saved subscriptions in Workbench

```sql
SELECT BIN_TO_UUID(owner_id) AS account_id, name, cost, billing_cycle, next_renewal
FROM subsave.subscriptions
ORDER BY next_renewal, name;
```
