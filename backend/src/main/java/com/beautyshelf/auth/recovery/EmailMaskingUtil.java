package com.beautyshelf.auth.recovery;

public final class EmailMaskingUtil {

    private EmailMaskingUtil() {
    }

    public static String mask(String email) {
        int atIndex = email.indexOf("@");
        if (atIndex <= 0) {
            return "***";
        }

        String localPart = email.substring(0, atIndex);
        String domain = email.substring(atIndex);
        int visibleLength = Math.min(3, Math.max(1, localPart.length()));
        return localPart.substring(0, visibleLength) + "***" + domain;
    }
}
