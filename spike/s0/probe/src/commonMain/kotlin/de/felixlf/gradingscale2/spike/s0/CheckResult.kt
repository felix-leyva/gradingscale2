package de.felixlf.gradingscale2.spike.s0

data class CheckResult(val check: String, val passed: Boolean, val observed: String) {
    override fun toString() = "S0 ${if (passed) "PASS" else "FAIL"} sqlite $check: $observed"
}
