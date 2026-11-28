package com.tolmol.app
import com.tolmol.app.feature.profile.domain.*
import com.tolmol.app.feature.profile.presentation.*
import com.tolmol.app.feature.auth.domain.Role
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import org.junit.Test
import org.junit.Assert.*
@OptIn(ExperimentalCoroutinesApi::class)
class EditProfileTest {
    @Test fun retryKeepsEditedFieldsAndSavePublishesUpdatedProfile() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val original=Profile("id","sid",null,"sid@example.org",setOf(Role.SELLER),null)
            var fail=true
            val repository=object: ProfileRepository {
                override suspend fun get()=original
                override suspend fun update(name: String,bio: String): Profile {
                    if(fail) {fail=false;error("Retry")}
                    return original.copy(displayName=name,bio=bio)
                }
            }
            val vm=EditProfileViewModel(GetProfileUseCase(repository),UpdateProfileUseCase(repository))
            advanceUntilIdle()
            assertFalse(vm.state.value.dirty)
            vm.event(EditProfileEvent.Name("invalid@name"))
            assertFalse(vm.state.value.valid)
            vm.event(EditProfileEvent.Name("sid.recycler"))
            vm.event(EditProfileEvent.Bio("Paper and metal"))
            vm.event(EditProfileEvent.Save);advanceUntilIdle()
            assertNotNull(vm.state.value.error)
            assertEquals("Paper and metal",vm.state.value.bio)
            assertNull(vm.state.value.saved)
            vm.event(EditProfileEvent.Save);advanceUntilIdle()
            assertEquals("sid.recycler",vm.state.value.saved?.displayName)
            assertEquals("Paper and metal",vm.state.value.saved?.bio)
        } finally {Dispatchers.resetMain()}
    }
}
