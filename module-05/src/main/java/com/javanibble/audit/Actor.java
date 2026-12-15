package com.javanibble.audit;

/**
 * The person or system behind an audit event.
 * <p>
 * A Java record: its fields are final and can only be set through its
 * constructor. Avro's reflection cannot set them after construction, so
 * Section 5.3 reads and writes it with a custom encoding.
 *
 * @param userId    the user's identifier, such as u-1001
 * @param role      the role the user acted in, such as CUSTOMER or TELLER
 * @param ipAddress the address the request came from, or {@code null} if unknown
 */
public record Actor(String userId, String role, String ipAddress) {
}
