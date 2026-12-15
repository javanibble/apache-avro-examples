package com.javanibble.audit;

/**
 * What a user did. Reflection maps a Java enum to an Avro enum with the same
 * symbols, in declaration order.
 */
public enum AuditAction {
    LOGIN,
    LOGOUT,
    VIEW_ACCOUNT,
    CHANGE_LIMIT
}
