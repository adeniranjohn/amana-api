package com.amana.api.user;

/**
 * Who can sign in. Workers have no accounts: they send their interest by email, and an operator registers them.
 */
public enum Role {
    /** Homes and businesses. Sign up themselves, post what they need and hire. */
    EMPLOYER,
    /** Amana staff. Follow up employers, register and check workers, arrange trials and hires, approve reviews. */
    OPERATOR,
    /** Platform managers. Everything operators do, plus payroll, business inquiries and adding operators. */
    MANAGER;

    public boolean isStaff() {
        return this == OPERATOR || this == MANAGER;
    }
}
