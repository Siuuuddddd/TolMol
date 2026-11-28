package com.tolmol.user.infra.database.repositories
import com.tolmol.user.service.ProfileStore
import com.tolmol.user.domain.model.*
import com.tolmol.platform.infra.config.Databases
import org.springframework.stereotype.Repository
import java.util.UUID
@Repository
class ProfileRepository(private val db: Databases) : ProfileStore {
    override fun get(id: UUID): Profile = db.users.sql.sql("""select a.*,p.bio,
        coalesce(nullif(nullif(trim(p.name),''),'TolMol member'),split_part(a.email,'@',1)) as display_name
        from accounts a left join account_profiles p on p.user_id=a.id where a.id=?""").param(id)
        .query { row,_ -> Profile(id,row.getString("display_name"),row.getString("bio"),row.getString("email"),
            row.getString("roles").split(',').map { Role.valueOf(it) }.toSet(),row.getTimestamp("joined_at")?.toInstant()) }.single()
    override fun update(id: UUID,name: String,bio: String): Profile = db.users.transactions.execute {
        db.users.sql.sql("select id from accounts where id=? for update").param(id).query(UUID::class.java).single()
        db.users.sql.sql("""insert into account_profiles(user_id,name,bio) values(?,?,?)
            on conflict(user_id) do update set name=excluded.name,bio=excluded.bio""").params(id,name,bio).update()
        get(id)
    }!!
}
