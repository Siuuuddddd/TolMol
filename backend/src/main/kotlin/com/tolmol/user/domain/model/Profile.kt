package com.tolmol.user.domain.model
import java.time.Instant
import java.util.UUID
data class Profile(val id: UUID,val displayName: String,val bio: String?,val email: String,
    val roles: Set<Role>,val createdAt: Instant?)
