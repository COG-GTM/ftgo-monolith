package net.chrisrichardson.ftgo.orderservice.web.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * Accounts allowed to call the order API, e.g.
 * {@code ftgo.security.users[0].username}, {@code .password} (an encoded password such as
 * {@code {bcrypt}...}), {@code .role} and {@code .actor-id}.
 */
@ConfigurationProperties("ftgo.security")
public class OrderSecurityProperties {

  private List<UserProperties> users = new ArrayList<>();

  public List<UserProperties> getUsers() {
    return users;
  }

  public void setUsers(List<UserProperties> users) {
    this.users = users;
  }

  public static class UserProperties {
    private String username;
    private String password;
    private FtgoRole role;
    private Long actorId;

    public String getUsername() {
      return username;
    }

    public void setUsername(String username) {
      this.username = username;
    }

    public String getPassword() {
      return password;
    }

    public void setPassword(String password) {
      this.password = password;
    }

    public FtgoRole getRole() {
      return role;
    }

    public void setRole(FtgoRole role) {
      this.role = role;
    }

    public Long getActorId() {
      return actorId;
    }

    public void setActorId(Long actorId) {
      this.actorId = actorId;
    }
  }
}
