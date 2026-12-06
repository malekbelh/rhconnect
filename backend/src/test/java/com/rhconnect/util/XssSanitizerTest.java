package com.rhconnect.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class XssSanitizerTest {

    @Test
    void plain_text_is_stored_unchanged_whatever_the_number_of_saves() {
        String text = "N'Golo & Fils : salaire <3000 et a < b, \"top\"";
        String once = XssSanitizer.sanitizeShortText(text, 1000);
        assertEquals(text, once);
        assertEquals(text, XssSanitizer.sanitizeShortText(once, 1000));
        assertEquals(text, XssSanitizer.sanitizeLongText(text, 5000));
    }

    @Test
    void html_is_removed_even_when_nested() {
        assertEquals("Bonjour", XssSanitizer.sanitizeLongText("<script>alert(1)</script>Bonjour", 5000));
        assertEquals("gras", XssSanitizer.sanitizeShortText("<b>gras</b>", 1000));
        assertFalse(XssSanitizer.sanitizeLongText("<scr<script>ipt>alert(1)</script>", 5000).contains("<script"));
        assertFalse(XssSanitizer.sanitizeLongText("<img src=x onerror=alert(1)>", 5000).contains("<img"));
    }
}
