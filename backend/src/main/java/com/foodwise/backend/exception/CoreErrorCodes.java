package com.foodwise.backend.exception;

/**
 * Standard error codes defined in FoodWise Core Module Architecture v1.3.2 Section 13.6.
 */
public final class CoreErrorCodes {

    private CoreErrorCodes() {
    }

    public static final String VALIDATION_FAILED = "VALIDATION_FAILED";
    public static final String UNIT_MISMATCH = "UNIT_MISMATCH";
    public static final String PREDICTION_ID_REQUIRED = "PREDICTION_ID_REQUIRED";
    public static final String PREDICTION_ID_NOT_ALLOWED = "PREDICTION_ID_NOT_ALLOWED";
    public static final String INVALID_SERVING_STATE = "INVALID_SERVING_STATE";
    public static final String DISH_ARCHIVED = "DISH_ARCHIVED";

    public static final String RESOURCE_NOT_FOUND = "RESOURCE_NOT_FOUND";

    public static final String DUPLICATE_RESOURCE = "DUPLICATE_RESOURCE";
    public static final String INVALID_EVENT_STATE = "INVALID_EVENT_STATE";
    public static final String LINEAGE_LOCKED = "LINEAGE_LOCKED";
    public static final String FEEDBACK_REVISION_CONFLICT = "FEEDBACK_REVISION_CONFLICT";
    public static final String INPUT_CHANGED = "INPUT_CHANGED";
    public static final String DEFAULT_UNIT_LOCKED = "DEFAULT_UNIT_LOCKED";
    public static final String PREDICTION_CONTENTION = "PREDICTION_CONTENTION";
    public static final String PREDICTION_WRITE_CONFLICT = "PREDICTION_WRITE_CONFLICT";

    public static final String INTERNAL_ERROR = "INTERNAL_ERROR";

    public static final String AI_PROVIDER_FAILED = "AI_PROVIDER_FAILED";
    public static final String AI_RESPONSE_INVALID = "AI_RESPONSE_INVALID";
}
