package net.chrisrichardson.ftgo.restaurantservice.domain;

import net.chrisrichardson.ftgo.domain.Restaurant;
import net.chrisrichardson.ftgo.restaurantservice.catalog.RestaurantCatalog;
import net.chrisrichardson.ftgo.restaurantservice.catalog.RestaurantSnapshot;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

import static java.util.stream.Collectors.toList;

public class LocalRestaurantCatalog implements RestaurantCatalog {

  private final RestaurantRepository restaurantRepository;

  public LocalRestaurantCatalog(RestaurantRepository restaurantRepository) {
    this.restaurantRepository = restaurantRepository;
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<RestaurantSnapshot> findById(long restaurantId) {
    return restaurantRepository.findById(restaurantId).map(this::snapshot);
  }

  private RestaurantSnapshot snapshot(Restaurant restaurant) {
    return new RestaurantSnapshot(restaurant.getId(), restaurant.getName(),
            restaurant.getMenuItems().stream()
                    .map(item -> new RestaurantSnapshot.MenuItem(item.getId(), item.getName(), item.getPrice()))
                    .collect(toList()),
            restaurant.getAddress());
  }
}
