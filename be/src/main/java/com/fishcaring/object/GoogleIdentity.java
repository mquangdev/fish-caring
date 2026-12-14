package com.fishcaring.object;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** What a verified Google ID token says about the person. */
@Getter
@AllArgsConstructor
public class GoogleIdentity {

    /** Google's stable id for the person. */
    private final String sub;
    private final String email;
    private final Boolean emailVerified;
    /** The name on the Google account; may be null. */
    private final String name;
}
