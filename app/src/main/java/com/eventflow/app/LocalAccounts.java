package com.eventflow.app;

import android.content.SharedPreferences;
import android.util.Base64;

import org.json.JSONException;
import org.json.JSONObject;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

import static com.eventflow.app.PlanData.*;

final class LocalAccounts {
    static final String ADMIN_LOGIN = "admin@eventflow.example";
    private static final String PREFIX = "account.v1.";
    private static final String SESSION = "session.account";
    private static final String LEGACY_SESSION = "session.role";
    private static final String ADMIN_ID = "demo-admin";
    private static final String COORDINATOR_ID = "demo-coordinator";
    private static final String SCHEME = "PBKDF2WithHmacSHA1";
    private static final int ITERATIONS = 600_000;

    record Account(String id, String login, String name, Role role, String division) {}
    private record Entry(Account account, Member member, byte[] salt, byte[] digest) {}

    private final SharedPreferences prefs;
    private final Map<String, Entry> profiles = new LinkedHashMap<>();

    LocalAccounts(SharedPreferences prefs) {
        this.prefs = prefs;
        seed(new Account(ADMIN_ID, ADMIN_LOGIN, "EventFlow Admin", Role.ADMIN, ""));
        seed(new Account(COORDINATOR_ID, COORDINATOR_EMAIL, "Alya Putri", Role.COORDINATOR, ""));
        Member alya = PlanData.member(EventData.CREW_ID);
        seed(new Account(alya.id(), alya.email(), alya.name(), Role.CREW, alya.division()));
        for (Map.Entry<String, ?> saved : prefs.getAll().entrySet()) {
            if (!saved.getKey().startsWith(PREFIX) || !(saved.getValue() instanceof String)) continue;
            try {
                JSONObject json = new JSONObject((String) saved.getValue());
                String id = json.getString("id");
                String login = json.getString("login");
                Role role = Role.valueOf(json.getString("role"));
                if (role == Role.ADMIN || profiles.containsKey(id) || reserved(login)
                        || !saved.getKey().equals(PREFIX + id) || !SCHEME.equals(json.getString("scheme"))
                        || json.getInt("iterations") != ITERATIONS) continue;
                Account account = new Account(id, login, json.getString("name"), role, json.getString("division"));
                byte[] salt = Base64.decode(json.getString("salt"), Base64.NO_WRAP);
                byte[] digest = Base64.decode(json.getString("hash"), Base64.NO_WRAP);
                if (salt.length != 16 || digest.length != 32) continue;
                Member member = role == Role.CREW ? new Member(id, account.name(), login, account.division(),
                        skills(json.getString("skills")), new Availability("", json.getString("start"),
                        json.getString("end")), "", true) : null;
                profiles.put(id, new Entry(account, member, salt, digest));
            } catch (JSONException | IllegalArgumentException ignored) {
                // Preserve an unreadable preference without granting access to it.
            }
        }
    }

    private void seed(Account account) {
        profiles.put(account.id(), new Entry(account, null, null, null));
    }

    Account current() {
        Map<String, ?> values = prefs.getAll();
        Object id = values.get(SESSION);
        if (id == null) {
            Object previousRole = values.get(LEGACY_SESSION);
            if (Role.COORDINATOR.name().equals(previousRole)) id = COORDINATOR_ID;
            else if (Role.CREW.name().equals(previousRole)
                    || (previousRole == null && Boolean.TRUE.equals(values.get("login")))) id = EventData.CREW_ID;
        }
        Entry entry = profiles.get(id);
        return entry == null ? null : entry.account();
    }

    boolean signIn(String login, String password) {
        String canonical = normalize(login);
        for (Entry entry : profiles.values()) {
            Account account = entry.account();
            boolean alias = account.id().equals(EventData.CREW_ID)
                    && normalize(EventData.CREW_ID).equals(canonical);
            if (!alias && !account.login().equals(canonical)) continue;
            boolean valid = entry.salt() == null ? EventData.PASSWORD.equals(password)
                    : MessageDigest.isEqual(entry.digest(), derive(password, entry.salt()));
            if (!valid) return false;
            prefs.edit().putString(SESSION, account.id()).remove(LEGACY_SESSION).remove("login").apply();
            return true;
        }
        return false;
    }

    void signOut() {
        prefs.edit().remove(SESSION).remove(LEGACY_SESSION).remove("login").apply();
    }

    List<Account> directory() {
        requireAdmin();
        List<Account> result = new ArrayList<>();
        for (Entry entry : profiles.values()) result.add(entry.account());
        return result;
    }

    List<Member> members() {
        List<Member> result = new ArrayList<>(MEMBERS);
        for (Entry entry : profiles.values()) if (entry.member() != null) result.add(entry.member());
        return result;
    }

    Member member(String id) {
        Entry entry = profiles.get(id);
        return entry != null && entry.member() != null ? entry.member() : PlanData.member(id);
    }

    synchronized Account create(String name, String login, Role role, String division, String skills,
                                String start, String end, String password, String confirmation) {
        requireAdmin();
        name = name.trim();
        login = normalize(login);
        if (name.isEmpty() || login.isEmpty()) throw new IllegalArgumentException("Enter a full name and login.");
        if (login.matches(".*\\s.*")) throw new IllegalArgumentException("The login cannot contain spaces.");
        if (reserved(login)) throw new IllegalArgumentException("This login is already in use.");
        if (role != Role.COORDINATOR && role != Role.CREW) {
            throw new IllegalArgumentException("Choose Event Coordinator or Crew Member.");
        }
        if (password.length() < 8) throw new IllegalArgumentException("Use at least eight password characters.");
        if (!password.equals(confirmation)) throw new IllegalArgumentException("Passwords do not match.");
        if (role == Role.CREW) {
            if (!DIVISIONS.contains(division)) throw new IllegalArgumentException("Choose a crew division.");
            EventStore.validateTime(start);
            EventStore.validateTime(end);
            if (start.compareTo(end) >= 0) throw new IllegalArgumentException("Availability must end after it starts.");
        } else {
            division = "";
        }
        String id = (role == Role.CREW ? "EF-" : "EC-") + UUID.randomUUID();
        Account account = new Account(id, login, name, role, division);
        Member member = role == Role.CREW ? new Member(id, name, login, division, skills(skills),
                new Availability("", start, end), "", true) : null;
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        byte[] digest = derive(password, salt);
        JSONObject record = EventStore.object("id", id, "login", login, "name", name, "role", role.name(),
                "division", division, "skills", skills, "start", start, "end", end,
                "scheme", SCHEME, "iterations", ITERATIONS,
                "salt", Base64.encodeToString(salt, Base64.NO_WRAP),
                "hash", Base64.encodeToString(digest, Base64.NO_WRAP));
        if (!prefs.edit().putString(PREFIX + id, record.toString()).commit()) {
            throw new IllegalArgumentException("Account could not be saved. Try again.");
        }
        profiles.put(id, new Entry(account, member, salt, digest));
        return account;
    }

    private void requireAdmin() {
        Account current = current();
        if (current == null || current.role() != Role.ADMIN) {
            throw new IllegalArgumentException("Administrator access required.");
        }
    }

    private boolean reserved(String login) {
        for (Member member : MEMBERS) {
            if (normalize(member.id()).equals(login) || normalize(member.email()).equals(login)) return true;
        }
        for (Entry entry : profiles.values()) if (entry.account().login().equals(login)) return true;
        return false;
    }

    private static List<String> skills(String raw) {
        if (raw.trim().isEmpty()) return Collections.emptyList();
        List<String> result = new ArrayList<>();
        for (String value : raw.split(",")) {
            String skill = value.trim();
            if (!skill.isEmpty()) result.add(skill);
        }
        return result;
    }

    private static String normalize(String value) { return value.trim().toLowerCase(Locale.ROOT); }

    private static byte[] derive(String password, byte[] salt) {
        char[] chars = password.toCharArray();
        PBEKeySpec spec = new PBEKeySpec(chars, salt, ITERATIONS, 256);
        try {
            // SHA-1 here is the PBKDF2 PRF, supported by Android API 24.
            return SecretKeyFactory.getInstance(SCHEME).generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Password hashing is unavailable.", e);
        } finally {
            spec.clearPassword();
            Arrays.fill(chars, '\0');
        }
    }
}
