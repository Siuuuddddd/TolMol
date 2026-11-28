package com.tolmol.app.feature.profile.data
import com.tolmol.app.feature.profile.domain.*
import com.tolmol.app.feature.profile.presentation.*
import org.koin.dsl.module
import org.koin.core.module.dsl.*
import retrofit2.Retrofit
val profileModule=module {
    single {get<Retrofit>().create(ProfileApi::class.java)}
    single<ProfileRepository> {ProfileRepositoryImpl(get())}
    factoryOf(::GetProfileUseCase)
    factoryOf(::UpdateProfileUseCase)
    factoryOf(::GetProfileActivityUseCase)
    viewModelOf(::ProfileViewModel)
    viewModelOf(::EditProfileViewModel)
}
