package com.tolmol.user.service
import org.springframework.stereotype.Service
import java.util.UUID
@Service
class ProfileService(private val store: ProfileStore) {
    fun get(id: UUID) = store.get(id)
    fun update(id: UUID,name: String,bio: String): com.tolmol.user.domain.model.Profile {
        val cleanedName=name.trim()
        val cleanedBio=bio.trim()
        require(cleanedName.matches(Regex("[A-Za-z0-9 _.]{3,24}"))) { "Username must be 3–24 letters, digits, spaces, underscores or dots" }
        require(cleanedBio.length<=500) { "Bio must be at most 500 characters" }
        return store.update(id,cleanedName,cleanedBio)
    }
}
