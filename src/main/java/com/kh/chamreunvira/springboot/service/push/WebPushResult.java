package com.kh.chamreunvira.springboot.service.push;

public record WebPushResult(Outcome outcome, int statusCode, String message) {

    public enum Outcome {
        SUCCESS,
        INVALID_SUBSCRIPTION,
        TRANSIENT_FAILURE,
        CONFIGURATION_ERROR
    }

    public static WebPushResult success(int statusCode) {
        return new WebPushResult(Outcome.SUCCESS, statusCode, null);
    }

    public static WebPushResult invalid(int statusCode, String message) {
        return new WebPushResult(Outcome.INVALID_SUBSCRIPTION, statusCode, message);
    }

    public static WebPushResult transientFailure(int statusCode, String message) {
        return new WebPushResult(Outcome.TRANSIENT_FAILURE, statusCode, message);
    }

    public static WebPushResult configurationError(String message) {
        return new WebPushResult(Outcome.CONFIGURATION_ERROR, 0, message);
    }
}
