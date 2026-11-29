package com.medicare.auth.entity;

/** The three kinds of user. The role travels inside the JWT as a claim. */
public enum Role {
    PATIENT, DOCTOR, ADMIN
}
