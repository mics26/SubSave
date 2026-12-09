package com.subsave;

import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.SessionAttribute;

import com.subsave.AccountStore.SessionAccount;

import static com.subsave.AccountStore.SessionAccount.ATTRIBUTE;
import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;

@RestController
@RequestMapping("/api/auth")
class AccountController {
    private final AccountStore accounts;

    AccountController(AccountStore accounts) {
        this.accounts = accounts;
    }

    record SessionResponse(AccountStore.User user) {}

    @GetMapping("/session")
    SessionResponse session(@SessionAttribute(name = ATTRIBUTE, required = false) SessionAccount session) {
        return new SessionResponse(accounts.currentAccount(session));
    }

    @PostMapping(path = "/register", consumes = APPLICATION_JSON_VALUE)
    ResponseEntity<SessionResponse> register(HttpServletRequest request, @RequestBody Map<String, Object> input) {
        var signedIn = accounts.register(input);
        return ResponseEntity.status(201).body(startSession(request, signedIn));
    }

    @PostMapping(path = "/login", consumes = APPLICATION_JSON_VALUE)
    SessionResponse login(HttpServletRequest request, @RequestBody Map<String, Object> input) {
        return startSession(request, accounts.login(input));
    }

    @PostMapping(path = "/logout", consumes = APPLICATION_JSON_VALUE)
    SessionResponse logout(HttpServletRequest request) {
        var session = request.getSession(false);
        if (session != null) session.invalidate();
        return new SessionResponse(null);
    }

    @PatchMapping(path = "/account", consumes = APPLICATION_JSON_VALUE)
    SessionResponse update(HttpServletRequest request,
                           @SessionAttribute(name = ATTRIBUTE, required = false) SessionAccount session,
                           @RequestBody Map<String, Object> input) {
        var updated = accounts.updateAccount(session, input);
        var activeSession = request.getSession(false);
        if (activeSession != null) saveSessionAccount(activeSession, updated);
        return new SessionResponse(updated.user());
    }

    @ExceptionHandler(DuplicateKeyException.class)
    ResponseEntity<Map<String, Object>> duplicateEmail() {
        return ResponseEntity.status(409).body(Map.of(
            "message", "An account already uses this email.",
            "fields", Map.of("email", "This email is already registered.")
        ));
    }

    private static SessionResponse startSession(HttpServletRequest request, AccountStore.SignIn signedIn) {
        var previousSession = request.getSession(false);
        if (previousSession != null) previousSession.invalidate();
        saveSessionAccount(request.getSession(), signedIn);
        return new SessionResponse(signedIn.user());
    }

    private static void saveSessionAccount(HttpSession session, AccountStore.SignIn signedIn) {
        session.setAttribute(ATTRIBUTE, new SessionAccount(signedIn.user().id(), signedIn.sessionVersion()));
    }
}
