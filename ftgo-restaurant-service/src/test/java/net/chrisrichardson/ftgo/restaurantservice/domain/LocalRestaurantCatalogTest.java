package net.chrisrichardson.ftgo.restaurantservice.domain;

import net.chrisrichardson.ftgo.common.Address;
import net.chrisrichardson.ftgo.common.Money;
import net.chrisrichardson.ftgo.domain.MenuItem;
import net.chrisrichardson.ftgo.domain.Restaurant;
import net.chrisrichardson.ftgo.domain.RestaurantMenu;
import net.chrisrichardson.ftgo.restaurantservice.catalog.RestaurantSnapshot;
import org.junit.Test;

import java.util.Collections;
import java.util.Optional;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class LocalRestaurantCatalogTest {

  private final RestaurantRepository repository = mock(RestaurantRepository.class);
  private final LocalRestaurantCatalog catalog = new LocalRestaurantCatalog(repository);

  @Test
  public void snapshotsMenuAndPickupAddress() {
    Address address = new Address("1 Main", "Suite 2", "Oakland", "CA", "94612", 37.8044, -122.2712);
    MenuItem item = new MenuItem("soup", "Soup", new Money("5.25"));
    Restaurant restaurant = new Restaurant("Test Kitchen", address,
            new RestaurantMenu(Collections.singletonList(item)));
    restaurant.setId(37L);
    when(repository.findById(37L)).thenReturn(Optional.of(restaurant));

    RestaurantSnapshot snapshot = catalog.findById(37L).get();
    item.setName("New item name");
    address.setLatitude(null);

    assertEquals(37L, snapshot.getId());
    assertEquals("Test Kitchen", snapshot.getName());
    assertEquals(1, snapshot.getMenuItems().size());
    RestaurantSnapshot.MenuItem menuItem = snapshot.findMenuItem("soup").get();
    assertEquals("soup", menuItem.getId());
    assertEquals("Soup", menuItem.getName());
    assertEquals(new Money("5.25"), menuItem.getPrice());
    Address pickup = snapshot.getPickupAddress();
    assertEquals("1 Main", pickup.getStreet1());
    assertEquals("Suite 2", pickup.getStreet2());
    assertEquals("Oakland", pickup.getCity());
    assertEquals("CA", pickup.getState());
    assertEquals("94612", pickup.getZip());
    assertEquals(Double.valueOf(37.8044), pickup.getLatitude());
    assertEquals(Double.valueOf(-122.2712), pickup.getLongitude());
  }

  @Test
  public void returnsEmptyForUnknownRestaurant() {
    when(repository.findById(42L)).thenReturn(Optional.empty());
    assertFalse(catalog.findById(42L).isPresent());
  }
}
