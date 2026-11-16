package com.truthlayer.app.domain.model

enum class PhantomStatus(val label: String) {
    GOOD_CONNECTIVITY("Good Connectivity"),
    DEGRADED_CONNECTIVITY("Degraded Connectivity"),
    SUSPECTED_PHANTOM_COVERAGE("Suspected Phantom Coverage"),
    WEAK_SIGNAL("Weak Signal"),
    INSUFFICIENT_EVIDENCE("Insufficient Evidence"),
    ENDPOINT_UNAVAILABLE("Endpoint Unavailable"),
    NON_CELLULAR_TRANSPORT("Non-Cellular Transport")
}
