package com.titan.core.domain.healthconnect

/** Every way a Health Connect operation can be refused before it reaches the provider. */
sealed class HealthConnectError(message: String) : IllegalStateException(message) {

    /** Health Connect is not usable on this device. */
    data class Unavailable(val availability: HealthConnectAvailability) :
        HealthConnectError("Health Connect is not available: $availability")

    /** The permission the operation needs has not been granted, or has been revoked since. */
    data class NotPermitted(val access: HealthConnectAccess) :
        HealthConnectError("Health Connect access $access has not been granted")
}
