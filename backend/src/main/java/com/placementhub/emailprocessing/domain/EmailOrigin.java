package com.placementhub.emailprocessing.domain;

public enum EmailOrigin {
    GMAIL,
    UPLOAD,
    PASTE,
    /** The built-in fictional sample; anything created from it is flagged as demo data. */
    SYNTHETIC
}
