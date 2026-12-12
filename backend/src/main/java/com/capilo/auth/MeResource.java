package com.capilo.auth;

import com.capilo.business.Business;
import io.quarkus.security.Authenticated;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.vertx.http.runtime.security.FormAuthenticationMechanism;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.Response;
import java.util.List;

/** Current user and logout (contracts/rest-api.md → Autenticación). */
@Path("/")
public class MeResource {

    public record BusinessSummary(Long id, String name, String slug) {
    }

    public record Me(String username, String fullName, String phone, String email, boolean emailVerified,
                     AppUser.DocumentType documentType, String documentNumber, String role,
                     List<BusinessSummary> businesses) {
    }

    @Inject
    SecurityIdentity identity;

    @GET
    @Path("me")
    @Authenticated
    public Me me() {
        Long userId = identity.getAttribute(BlockedAccountAugmentor.USER_ID);
        AppUser user = AppUser.findById(userId);
        List<BusinessSummary> businesses = Business.<Business>find(
                        "select b from Business b where b.id in "
                                + "(select a.businessId from BusinessAccess a where a.userId = ?1) order by b.name",
                        userId)
                .list()
                .stream()
                .map(b -> new BusinessSummary(b.id, b.name, b.slug))
                .toList();
        return new Me(user.username, user.fullName, user.phone, user.email, user.emailVerified, user.documentType,
                user.documentNumber, user.role, businesses);
    }

    @POST
    @Path("auth/logout")
    public Response logout() {
        if (!identity.isAnonymous()) {
            FormAuthenticationMechanism.logout(identity);
        }
        return Response.noContent().build();
    }
}
