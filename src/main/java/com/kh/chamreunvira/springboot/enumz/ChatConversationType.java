package com.kh.chamreunvira.springboot.enumz;

public enum ChatConversationType {
    /** General one-to-one chat between any two users. */
    DIRECT,
    /** One-to-one chat started from a marketplace listing (customer <-> seller). */
    MARKETPLACE,
    /** Multi-user group conversation. */
    GROUP
}
