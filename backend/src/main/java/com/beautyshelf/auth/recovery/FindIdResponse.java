package com.beautyshelf.auth.recovery;

import java.util.List;

public record FindIdResponse(
    List<String> maskedEmails,
    String message
) {
}
