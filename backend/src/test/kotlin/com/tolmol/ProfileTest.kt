package com.tolmol
import com.tolmol.user.service.*
import com.tolmol.user.domain.model.Role
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.web.client.TestRestTemplate
import org.springframework.http.*
class ProfileTest : MarketFixture() {
    @Autowired lateinit var profiles: ProfileService
    @Autowired lateinit var http: TestRestTemplate
    @Autowired lateinit var issuer: TokenIssuer
    @Autowired lateinit var databases: com.tolmol.platform.infra.config.Databases
    @Test fun publicSellerNameUsesProfileWithoutExposingEmailPrefix() {
        val owner=user(Role.SELLER)
        val listing=lot(owner)
        for (name in listOf("TolMol member","   ")) {
            databases.users.sql.sql("update account_profiles set name=? where user_id=?").params(name,owner).update()
            assertEquals("TolMol member",market.describe(owner,listing.id).sellerName)
        }
        databases.users.sql.sql("delete from account_profiles where user_id=?").param(owner).update()
        assertEquals("TolMol member",market.describe(owner,listing.id).sellerName)
        profiles.update(owner,"Paper Recycler","")
        assertEquals("Paper Recycler",market.describe(owner,listing.id).sellerName)
    }
    @Test fun ownProfileUpdatesWithoutAffectingOtherAccountsOrExistingListings() {
        val owner=user(Role.SELLER);val stranger=user(Role.SELLER);val original=profiles.get(stranger)
        val listing=lot(owner)
        val headers=HttpHeaders().apply {setBearerAuth(issuer.issue(owner));contentType=MediaType.APPLICATION_JSON}
        val get=http.exchange("/users/me",HttpMethod.GET,HttpEntity<Void>(headers),com.tolmol.user.domain.model.Profile::class.java)
        assertEquals(owner,get.body!!.id)
        assertNotNull(get.body!!.email)
        val body="""{"displayName":"  sid.test  ","bio":"  Paper recycler  ","id":"$stranger"}"""
        // PATCH route chooses identity exclusively from JWT, ignoring any client-supplied ID.
        val client=java.net.http.HttpClient.newHttpClient()
        fun patch(name: String,bio: String): Int {
            val port=java.net.URI(http.rootUri).port
            val data="""{"displayName":"$name","bio":"$bio","id":"$stranger"}"""
            val req=java.net.http.HttpRequest.newBuilder(java.net.URI("http://localhost:$port/users/me"))
                .header("Authorization","Bearer "+issuer.issue(owner)).header("Content-Type","application/json")
                .method("PATCH",java.net.http.HttpRequest.BodyPublishers.ofString(data)).build()
            return client.send(req,java.net.http.HttpResponse.BodyHandlers.ofString()).statusCode()
        }
        assertEquals(200,patch("  sid.test  ","  Paper recycler  "))
        assertEquals("sid.test",profiles.get(owner).displayName)
        assertEquals("Paper recycler",profiles.get(owner).bio)
        assertEquals(original,profiles.get(stranger))
        assertEquals("sid.test",market.describe(owner,listing.id).sellerName)
        assertEquals(400,patch("bad@name",""))
        assertEquals(400,patch("sid","a".repeat(501)))
        assertEquals(401,http.getForEntity("/users/me",String::class.java).statusCode.value())
    }
}
