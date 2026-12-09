package com.subsave;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import static com.subsave.RequestFields.text;
import static com.subsave.RequestFields.trim;

record AccountDetails(String name, String email, String password) {
    static AccountDetails forProfile(Map<String, Object> data, boolean requirePassword) {
        Map<String, String> fields = new LinkedHashMap<>();
        String name = trim(text(data, "name"));
        String password = text(data, "password");
        if (name.isEmpty() || name.length() > 80) {
            fields.put("name", "Enter a name between 1 and 80 characters.");
        }
        String email = validateEmail(text(data, "email"), fields);
        if (requirePassword && (password.length() < 8 || password.length() > 128 || trim(password).isEmpty())) {
            fields.put("password", "Use a password between 8 and 128 characters.");
        }
        requireValid(fields);
        return new AccountDetails(name, email, password);
    }

    static AccountDetails forLogin(Map<String, Object> data) {
        Map<String, String> fields = new LinkedHashMap<>();
        String email = validateEmail(text(data, "email"), fields);
        String password = text(data, "password");
        if (!validLoginPassword(password)) fields.put("password", "Enter your password.");
        requireValid(fields);
        return new AccountDetails("", email, password);
    }

    private static String validateEmail(String rawEmail, Map<String, String> fields) {
        String email = trim(rawEmail).toLowerCase(Locale.ROOT);
        int at = email.indexOf('@');
        int dot = email.lastIndexOf('.');
        boolean hasSpace = email.codePoints().anyMatch(c -> Character.isWhitespace(c) || Character.isSpaceChar(c) || c == '\uFEFF');
        boolean hasAddressParts = at > 0 && at == email.lastIndexOf('@') && dot > at + 1 && dot < email.length() - 1;
        if (rawEmail.length() > 254 || email.length() > 254 || hasSpace || !hasAddressParts) {
            fields.put("email", "Enter a valid email address.");
        }
        return email;
    }

    private static void requireValid(Map<String, String> fields) {
        if (!fields.isEmpty()) {
            throw new ApiError(400, "Please check the highlighted fields.", fields);
        }
    }

    static boolean validLoginPassword(String password) {
        return !password.isEmpty() && password.length() <= 128;
    }
}
