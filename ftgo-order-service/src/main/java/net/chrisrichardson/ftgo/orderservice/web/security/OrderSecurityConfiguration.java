package net.chrisrichardson.ftgo.orderservice.web.security;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.Map;

/**
 * Requires HTTP Basic authentication for the order API. Per-order and per-role authorization
 * is enforced by {@link net.chrisrichardson.ftgo.orderservice.web.OrderController}.
 */
@Configuration
@EnableWebSecurity
@EnableConfigurationProperties(OrderSecurityProperties.class)
public class OrderSecurityConfiguration extends WebSecurityConfigurerAdapter {

  @Override
  protected void configure(HttpSecurity http) throws Exception {
    http
            .requestMatchers().mvcMatchers("/orders", "/orders/**")
            .and()
            .csrf().disable()
            .sessionManagement().sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            .and()
            .httpBasic()
            .and()
            .authorizeRequests()
            .anyRequest().authenticated();
  }

  @Bean
  public PasswordEncoder passwordEncoder() {
    return PasswordEncoderFactories.createDelegatingPasswordEncoder();
  }

  @Bean
  public UserDetailsService userDetailsService(OrderSecurityProperties properties) {
    Map<String, OrderSecurityProperties.UserProperties> users = new HashMap<>();
    for (OrderSecurityProperties.UserProperties user : properties.getUsers()) {
      if (!StringUtils.hasText(user.getUsername()) || !StringUtils.hasText(user.getPassword())
              || user.getPassword().matches("\\{[^}]*}\\s*") || user.getRole() == null)
        throw new IllegalStateException("ftgo.security.users entries need a username, a non-empty password and a role");
      if (user.getRole() != FtgoRole.ADMIN && user.getActorId() == null)
        throw new IllegalStateException("ftgo.security.users entry " + user.getUsername() + " needs an actor-id");
      if (users.put(user.getUsername(), user) != null)
        throw new IllegalStateException("Duplicate ftgo.security.users entry " + user.getUsername());
    }
    return username -> {
      OrderSecurityProperties.UserProperties user = users.get(username);
      if (user == null)
        throw new UsernameNotFoundException(username);
      return new FtgoUser(user.getUsername(), user.getPassword(), user.getRole(), user.getActorId());
    };
  }
}
