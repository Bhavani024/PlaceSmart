package com.placesmart.placesmart.service;

/** A validation problem found while processing a form; optionally tied to one form field. */
public class FormException extends RuntimeException {
    private final String field;

    public FormException(String field, String message) {
        super(message);
        this.field = field;
    }

    /** Name of the form field to attach the message to, or null for a general error. */
    public String getField() { return field; }
}
