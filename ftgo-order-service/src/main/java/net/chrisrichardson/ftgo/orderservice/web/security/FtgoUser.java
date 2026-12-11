package net.chrisrichardson.ftgo.orderservice.web.security;

import net.chrisrichardson.ftgo.domain.Order;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;

import java.util.Arrays;
import java.util.Collections;
import java.util.Objects;

/**
 * An authenticated caller. {@code actorId} is the id of the consumer, restaurant or courier
 * the caller acts as; it is null for {@link FtgoRole#ADMIN}.
 */
public class FtgoUser extends User {

  private final FtgoRole role;
  private final Long actorId;

  public FtgoUser(String username, String password, FtgoRole role, Long actorId) {
    super(username, password, Collections.singletonList(new SimpleGrantedAuthority("ROLE_" + role.name())));
    this.role = role;
    this.actorId = actorId;
  }

  public FtgoRole getRole() {
    return role;
  }

  public Long getActorId() {
    return actorId;
  }

  public boolean hasRoleOrIsAdmin(FtgoRole... roles) {
    return role == FtgoRole.ADMIN || Arrays.asList(roles).contains(role);
  }

  public boolean canAccess(Order order) {
    switch (role) {
      case ADMIN:
        return true;
      case CONSUMER:
        return Objects.equals(actorId, order.getConsumerId());
      case RESTAURANT:
        return order.getRestaurant() != null && Objects.equals(actorId, order.getRestaurant().getId());
      case COURIER:
        return order.getAssignedCourier() != null && Objects.equals(actorId, order.getAssignedCourier().getId());
      default:
        return false;
    }
  }
}
