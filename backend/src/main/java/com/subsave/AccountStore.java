package com.subsave;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.subsave.RequestFields.text;

@Service
class AccountStore {
    private final JdbcClient jdbc;
    private final Pbkdf2PasswordEncoder passwords = Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8();

    AccountStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    record User(String id, String name, String email) {}
    record SessionAccount(String id, long version) {
        static final String ATTRIBUTE = "subsaveAccount";
    }
    record SignIn(User user, long sessionVersion) {}
    private record Profile(User user, String passwordHash, long sessionVersion) {}

    User currentAccount(SessionAccount session) {
        if (session == null) return null;
        return jdbc.sql("""
            SELECT BIN_TO_UUID(account_id) AS id, display_name AS name, email
            FROM account_profiles
            WHERE account_id = UUID_TO_BIN(:id) AND session_version = :version
            """)
            .param("id", session.id()).param("version", session.version())
            .query((row, number) -> readUser(row)).optional().orElse(null);
    }

    @Transactional
    public SignIn register(Map<String, Object> input) {
        var details = AccountDetails.forProfile(input, true);
        var user = new User(UUID.randomUUID().toString(), details.name(), details.email());
        String passwordHash = passwords.encode(details.password());

        jdbc.sql("INSERT INTO accounts (id) VALUES (UUID_TO_BIN(:id))").param("id", user.id()).update();
        jdbc.sql("""
            INSERT INTO account_profiles (account_id, display_name, email, password_hash)
            VALUES (UUID_TO_BIN(:id), :name, :email, :passwordHash)
            """)
            .param("id", user.id()).param("name", user.name()).param("email", user.email())
            .param("passwordHash", passwordHash).update();
        return new SignIn(user, 0);
    }

    SignIn login(Map<String, Object> input) {
        var details = AccountDetails.forLogin(input);
        var profile = jdbc.sql("""
            SELECT BIN_TO_UUID(account_id) AS id, display_name AS name, email, password_hash, session_version
            FROM account_profiles WHERE email = :email
            """)
            .param("email", details.email()).query((row, number) -> readProfile(row)).optional().orElse(null);

        if (profile == null || profile.passwordHash() == null || !passwords.matches(details.password(), profile.passwordHash())) {
            throw new ApiError(401, "Email or password is incorrect. Please try again.");
        }
        return new SignIn(profile.user(), profile.sessionVersion());
    }

    @Transactional
    public SignIn updateAccount(SessionAccount session, Map<String, Object> input) {
        if (session == null || !session.id().equals(text(input, "accountId"))) throw ApiError.changedSession();
        boolean changePassword = !"".equals(input.getOrDefault("password", ""));
        var details = AccountDetails.forProfile(input, changePassword);
        var profile = jdbc.sql("""
            SELECT BIN_TO_UUID(account_id) AS id, display_name AS name, email, password_hash, session_version
            FROM account_profiles WHERE account_id = UUID_TO_BIN(:id) AND session_version = :version
            FOR UPDATE
            """)
            .param("id", session.id()).param("version", session.version())
            .query((row, number) -> readProfile(row)).optional().orElseThrow(ApiError::changedSession);

        boolean changeCredentials = changePassword || !details.email().equals(profile.user().email());
        String currentPassword = text(input, "currentPassword");
        if (changeCredentials && (!AccountDetails.validLoginPassword(currentPassword)
            || !passwords.matches(currentPassword, profile.passwordHash()))) {
            throw new ApiError(400, "Confirm your current password to change your email or password.",
                Map.of("currentPassword", "Enter your correct current password."));
        }

        var user = new User(profile.user().id(), details.name(), details.email());
        String passwordHash = changePassword ? passwords.encode(details.password()) : profile.passwordHash();
        // An older browser session stops working after an email or password change.
        long version = profile.sessionVersion() + (changeCredentials ? 1 : 0);
        jdbc.sql("""
            UPDATE account_profiles SET display_name = :name, email = :email,
                password_hash = :passwordHash, session_version = :version
            WHERE account_id = UUID_TO_BIN(:id)
            """)
            .param("id", user.id()).param("name", user.name()).param("email", user.email())
            .param("passwordHash", passwordHash).param("version", version).update();
        return new SignIn(user, version);
    }

    private static User readUser(ResultSet row) throws SQLException {
        return new User(row.getString("id"), row.getString("name"), row.getString("email"));
    }

    private static Profile readProfile(ResultSet row) throws SQLException {
        return new Profile(readUser(row), row.getString("password_hash"), row.getLong("session_version"));
    }
}
