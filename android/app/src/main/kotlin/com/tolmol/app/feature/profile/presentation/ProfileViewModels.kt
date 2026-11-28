package com.tolmol.app.feature.profile.presentation
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tolmol.app.feature.profile.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class ProfileUiState(val profile: Profile?=null,val activity: ProfileActivity?=null,val loading: Boolean=false,val error: String?=null)
sealed interface ProfileEvent {data object Refresh: ProfileEvent}
class ProfileViewModel(private val get: GetProfileUseCase,private val activity: GetProfileActivityUseCase): ViewModel() {
    private val mutable=MutableStateFlow(ProfileUiState())
    val state=mutable.asStateFlow()
    fun event(event: ProfileEvent) {if(event==ProfileEvent.Refresh) refresh()}
    fun updated(profile: Profile) {mutable.value=mutable.value.copy(profile=profile)}
    private fun refresh() {
        if(mutable.value.loading) return
        mutable.value=mutable.value.copy(loading=true,error=null)
        viewModelScope.launch {
            try {
                val profile=get()
                mutable.value=mutable.value.copy(profile=profile)
                mutable.value=mutable.value.copy(activity=activity(profile),loading=false)
            } catch(e: CancellationException) {throw e}
            catch(e: Exception) {mutable.value=mutable.value.copy(loading=false,error=e.message ?: "Could not load profile. Retry.")}
        }
    }
}

data class EditProfileUiState(val original: Profile?=null,val name: String="",val bio: String="",val loading: Boolean=false,val error: String?=null,val saved: Profile?=null) {
    val dirty get()=original!=null && (name!=original.displayName || bio!=original.bio.orEmpty())
    val valid get()=name.trim().matches(Regex("[A-Za-z0-9 _.]{3,24}")) && bio.trim().length<=500
}
sealed interface EditProfileEvent {
    data class Name(val value: String): EditProfileEvent
    data class Bio(val value: String): EditProfileEvent
    data object Save: EditProfileEvent
    data object RetryLoad: EditProfileEvent
}
class EditProfileViewModel(private val get: GetProfileUseCase,private val update: UpdateProfileUseCase): ViewModel() {
    private val mutable=MutableStateFlow(EditProfileUiState())
    val state=mutable.asStateFlow()
    init {load()}
    fun event(event: EditProfileEvent) {
        if(mutable.value.loading) return
        when(event) {
            is EditProfileEvent.Name -> mutable.value=mutable.value.copy(name=event.value,error=null)
            is EditProfileEvent.Bio -> mutable.value=mutable.value.copy(bio=event.value,error=null)
            EditProfileEvent.Save -> save()
            EditProfileEvent.RetryLoad -> load()
        }
    }
    private fun load() {
        mutable.value=mutable.value.copy(loading=true,error=null)
        viewModelScope.launch {
            try {val p=get();mutable.value=EditProfileUiState(p,p.displayName,p.bio.orEmpty())}
            catch(e: CancellationException) {throw e}
            catch(e: Exception) {mutable.value=mutable.value.copy(loading=false,error=e.message ?: "Could not load profile.")}
        }
    }
    private fun save() {
        val current=mutable.value
        if(!current.dirty || !current.valid) return
        mutable.value=current.copy(loading=true,error=null)
        viewModelScope.launch {
            try {val p=update(current.name,current.bio);mutable.value=mutable.value.copy(loading=false,saved=p)}
            catch(e: CancellationException) {throw e}
            catch(e: Exception) {mutable.value=mutable.value.copy(loading=false,error=e.message ?: "Could not save profile. Retry.")}
        }
    }
}
