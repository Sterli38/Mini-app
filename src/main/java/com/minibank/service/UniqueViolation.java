package com.minibank.service;

import org.hibernate.exception.ConstraintViolationException;

/** Проверка «матрёшки» исключений: есть ли внутри нарушение UNIQUE (SQLState 23505). */
final class UniqueViolation {
    private static final String UNIQUE_VIOLATION = "23505";

    private UniqueViolation() {
    }

    static boolean isCause(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof ConstraintViolationException cve && UNIQUE_VIOLATION.equals(cve.getSQLState())) {
                return true;
            }
        }
        return false;
    }
}
