package com.placesmart.placesmart.dto;

/** Shared validation regexes so every form validates the same way. */
public final class Patterns {
    private Patterns() {}

    public static final String PERSON_NAME = "^[\\p{L}][\\p{L} .'-]*$";
    public static final String PERSON_NAME_MSG = "Name may contain only letters, spaces, dots, apostrophes and hyphens";

    public static final String EMAIL = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$";
    public static final String EMAIL_MSG = "Enter a valid email address";

    public static final String PASSWORD = "^(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).+$";
    public static final String PASSWORD_MSG = "Password must contain a capital letter, a number and a special character";

    public static final String ROLL_NO = "^[A-Za-z0-9][A-Za-z0-9/_.-]{1,29}$";
    public static final String ROLL_NO_MSG = "Roll number must be 2-30 characters: letters, digits, / _ . -";

    public static final String PHONE = "^[0-9]{10}$";
    public static final String PHONE_MSG = "Enter a 10-digit mobile number";
}
