package com.beautyshelf.auth.email;

public record EmailMessage(String recipient, String subject, String body) {
}
