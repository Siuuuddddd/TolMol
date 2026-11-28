package com.tolmol.user.api.controllers
import com.tolmol.user.service.ProfileService
import org.springframework.web.bind.annotation.*
import java.security.Principal
import java.util.UUID
@RestController
@RequestMapping("/users/me")
class ProfileController(private val profiles: ProfileService) {
    data class UpdateProfileRequest(val displayName: String,val bio: String)
    @GetMapping fun get(principal: Principal) = profiles.get(UUID.fromString(principal.name))
    @PatchMapping fun update(principal: Principal,@RequestBody body: UpdateProfileRequest) =
        profiles.update(UUID.fromString(principal.name),body.displayName,body.bio)
}
