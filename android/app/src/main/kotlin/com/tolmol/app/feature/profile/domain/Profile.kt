package com.tolmol.app.feature.profile.domain
import com.tolmol.app.feature.auth.domain.Role
import com.tolmol.app.feature.listing.domain.ListingUseCase
import com.tolmol.app.feature.bidding.domain.BiddingUseCase
import com.tolmol.app.feature.deal.domain.DealUseCase
import com.tolmol.app.feature.deal.domain.DealState
import java.time.Instant

data class Profile(val id: String,val displayName: String,val bio: String?,val email: String,val roles: Set<Role>,val createdAt: String?)
data class ProfileActivity(val activeListings: Int=0,val bidsPlaced: Int=0,val completedDeals: Int=0)
interface ProfileRepository {
    suspend fun get(): Profile
    suspend fun update(name: String,bio: String): Profile
}
class GetProfileUseCase(private val repository: ProfileRepository) {suspend operator fun invoke()=repository.get()}
class UpdateProfileUseCase(private val repository: ProfileRepository) {suspend operator fun invoke(name: String,bio: String)=repository.update(name,bio)}
class GetProfileActivityUseCase(private val listings: ListingUseCase,private val bids: BiddingUseCase,private val deals: DealUseCase) {
    suspend operator fun invoke(profile: Profile): ProfileActivity {
        var active=0
        if(Role.SELLER in profile.roles) {
            var after: String?=null
            do {
                val page=listings.mine(after)
                active+=page.count {it.status=="OPEN" && Instant.parse(it.deadline).isAfter(Instant.now())}
                val next=page.lastOrNull()?.id
                val more=page.size>=25 && next!=after
                after=next
            } while(more)
        }
        var count=0
        if(Role.BUYER in profile.roles) {
            var after: String?=null
            do {
                val page=bids.mine(after)
                count+=page.size
                val next=page.lastOrNull()?.id
                val more=page.size>=25 && next!=after
                after=next
            } while(more)
        }
        return ProfileActivity(active,count,deals.mine().count {it.state==DealState.COMPLETED})
    }
}
