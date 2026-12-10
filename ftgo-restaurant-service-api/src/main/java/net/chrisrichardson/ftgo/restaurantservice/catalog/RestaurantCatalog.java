package net.chrisrichardson.ftgo.restaurantservice.catalog;

import java.util.Optional;

public interface RestaurantCatalog {

  Optional<RestaurantSnapshot> findById(long restaurantId);
}
