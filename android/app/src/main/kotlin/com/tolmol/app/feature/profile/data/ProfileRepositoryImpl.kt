package com.tolmol.app.feature.profile.data
import com.tolmol.app.feature.profile.domain.*
import com.tolmol.app.feature.auth.domain.Role
import kotlinx.serialization.Serializable
import kotlinx.coroutines.CancellationException
import retrofit2.http.*
import com.tolmol.app.core.network.serverMessage
@Serializable data class ProfileDto(val id: String,val displayName: String,val bio: String?=null,val email: String,val roles: Set<Role>,val createdAt: String?=null)
@Serializable data class UpdateProfileRequest(val displayName: String,val bio: String)
interface ProfileApi {
    @GET("users/me") suspend fun get(): ProfileDto
    @PATCH("users/me") suspend fun update(@Body body: UpdateProfileRequest): ProfileDto
}
class ProfileRepositoryImpl(private val api: ProfileApi): ProfileRepository {
    private fun ProfileDto.domain()=Profile(id,displayName.takeIf {it.isNotBlank() && it!="TolMol member"} ?: email.substringBefore('@'),bio,email,roles,createdAt)
    override suspend fun get() = request {api.get().domain()}
    override suspend fun update(name: String,bio: String) = request {api.update(UpdateProfileRequest(name.trim(),bio.trim())).domain()}
    private suspend fun <T> request(action: suspend ()->T): T = try {action()}
        catch(e: CancellationException) {throw e}
        catch(e: Exception) {throw IllegalStateException(e.serverMessage(),e)}
}
