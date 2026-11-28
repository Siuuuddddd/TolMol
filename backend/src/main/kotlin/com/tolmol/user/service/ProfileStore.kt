package com.tolmol.user.service
import com.tolmol.user.domain.model.Profile
import java.util.UUID
interface ProfileStore {
    fun get(id: UUID): Profile
    fun update(id: UUID,name: String,bio: String): Profile
}
