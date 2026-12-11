package com.capilo.admin;

import com.capilo.auth.AppUser;
import com.capilo.business.Business;
import com.capilo.business.BusinessAccess;
import com.capilo.common.ApiExceptions;
import jakarta.annotation.security.RolesAllowed;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.core.Response;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Platform administration: access per business and account blocking (HU9, RF-25, RF-26, RF-33). */
@Path("/admin")
@RolesAllowed(AppUser.ROLE_ADMIN)
public class AdminResource {

    public record ManagerRef(Long id, String email, boolean blocked) {
    }

    public record BusinessRef(Long id, String name) {
    }

    public record BusinessWithManagers(Long id, String name, String slug, List<ManagerRef> managers) {
    }

    public record ManagerWithBusinesses(Long id, String email, boolean blocked, List<BusinessRef> businesses) {
    }

    @GET
    @Path("businesses")
    public List<BusinessWithManagers> businesses() {
        Map<Long, AppUser> managers = managersById();
        List<BusinessAccess> accesses = BusinessAccess.listAll();
        return Business.<Business>list("pendingVerification = false order by name").stream()
                .map(b -> new BusinessWithManagers(b.id, b.name, b.slug, accesses.stream()
                        .filter(a -> a.businessId.equals(b.id) && managers.containsKey(a.userId))
                        .map(a -> managers.get(a.userId))
                        .map(u -> new ManagerRef(u.id, u.email, u.blocked))
                        .toList()))
                .toList();
    }

    @GET
    @Path("managers")
    public List<ManagerWithBusinesses> managers() {
        Map<Long, Business> businesses = Business.<Business>listAll().stream()
                .collect(Collectors.toMap(b -> b.id, Function.identity()));
        List<BusinessAccess> accesses = BusinessAccess.listAll();
        return AppUser.<AppUser>list("role = ?1 and emailVerified = true order by email", AppUser.ROLE_MANAGER).stream()
                .map(u -> new ManagerWithBusinesses(u.id, u.email, u.blocked, accesses.stream()
                        .filter(a -> a.userId.equals(u.id))
                        .map(a -> businesses.get(a.businessId))
                        .filter(b -> !b.pendingVerification)
                        .map(b -> new BusinessRef(b.id, b.name))
                        .toList()))
                .toList();
    }

    @PUT
    @Path("businesses/{businessId}/managers/{userId}")
    @Transactional
    public Response grant(@PathParam("businessId") Long businessId, @PathParam("userId") Long userId) {
        requireBusiness(businessId);
        requireManager(userId);
        if (!BusinessAccess.exists(businessId, userId)) {
            BusinessAccess access = new BusinessAccess();
            access.businessId = businessId;
            access.userId = userId;
            access.persist();
        }
        return Response.noContent().build();
    }

    @DELETE
    @Path("businesses/{businessId}/managers/{userId}")
    @Transactional
    public Response revoke(@PathParam("businessId") Long businessId, @PathParam("userId") Long userId) {
        BusinessAccess.delete("businessId = ?1 and userId = ?2", businessId, userId);
        return Response.noContent().build();
    }

    @POST
    @Path("managers/{userId}/block")
    @Transactional
    public Response block(@PathParam("userId") Long userId) {
        requireManager(userId).blocked = true;
        return Response.noContent().build();
    }

    @POST
    @Path("managers/{userId}/unblock")
    @Transactional
    public Response unblock(@PathParam("userId") Long userId) {
        requireManager(userId).blocked = false;
        return Response.noContent().build();
    }

    private static Map<Long, AppUser> managersById() {
        return AppUser.<AppUser>list("role = ?1 and emailVerified = true", AppUser.ROLE_MANAGER).stream()
                .collect(Collectors.toMap(u -> u.id, Function.identity()));
    }

    private static void requireBusiness(Long businessId) {
        Business business = Business.findById(businessId);
        // Pending registrations are invisible to the administrator (spec 002, CA-05)
        if (business == null || business.pendingVerification) {
            throw ApiExceptions.notFound("El negocio no existe.");
        }
    }

    private static AppUser requireManager(Long userId) {
        AppUser user = AppUser.findById(userId);
        if (user == null || !user.isManager() || !user.emailVerified) {
            throw ApiExceptions.notFound("El gestor no existe.");
        }
        return user;
    }
}
