package net.chrisrichardson.ftgo.restaurantservice.catalog;

import net.chrisrichardson.ftgo.common.Address;
import net.chrisrichardson.ftgo.common.Money;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

public final class RestaurantSnapshot {

  private final long id;
  private final String name;
  private final List<MenuItem> menuItems;
  private final Address pickupAddress;

  public RestaurantSnapshot(long id, String name, List<MenuItem> menuItems, Address pickupAddress) {
    this.id = id;
    this.name = name;
    this.menuItems = Collections.unmodifiableList(new ArrayList<>(menuItems));
    this.pickupAddress = copyAddress(pickupAddress);
  }

  public long getId() {
    return id;
  }

  public String getName() {
    return name;
  }

  public List<MenuItem> getMenuItems() {
    return menuItems;
  }

  public Optional<MenuItem> findMenuItem(String menuItemId) {
    return menuItems.stream().filter(item -> item.getId().equals(menuItemId)).findFirst();
  }

  public Address getPickupAddress() {
    return copyAddress(pickupAddress);
  }

  private static Address copyAddress(Address address) {
    return address == null ? null : new Address(address.getStreet1(), address.getStreet2(),
            address.getCity(), address.getState(), address.getZip(),
            address.getLatitude(), address.getLongitude());
  }

  public static final class MenuItem {
    private final String id;
    private final String name;
    private final Money price;

    public MenuItem(String id, String name, Money price) {
      this.id = id;
      this.name = name;
      this.price = price;
    }

    public String getId() {
      return id;
    }

    public String getName() {
      return name;
    }

    public Money getPrice() {
      return price;
    }
  }
}
