package net.chrisrichardson.ftgo.courierservice.domain;

import net.chrisrichardson.ftgo.common.Address;
import net.chrisrichardson.ftgo.common.PersonName;
import net.chrisrichardson.ftgo.courierservice.api.delivery.NoCourierAvailableException;
import net.chrisrichardson.ftgo.domain.Action;
import net.chrisrichardson.ftgo.domain.Courier;
import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

public class CourierAssignmentStrategyTest {

  private DistanceOptimizedCourierAssignmentStrategy strategy;
  private Address pickup;

  @Before
  public void setUp() {
    strategy = new DistanceOptimizedCourierAssignmentStrategy();

    pickup = new Address("1 Main St", null, "Oakland", "CA", "94612",
            37.8044, -122.2712);
  }

  @Test(expected = NoCourierAvailableException.class)
  public void shouldThrowWhenNoCouriersAvailable() {
    assignCourier(Collections.emptyList(), pickup);
  }

  @Test
  public void shouldAssignClosestCourier() {
    Courier nearCourier = makeCourier("Near", 37.8050, -122.2720);
    Courier farCourier = makeCourier("Far", 37.9000, -122.4000);

    Courier assigned = assignCourier(Arrays.asList(nearCourier, farCourier), pickup);

    assertEquals(nearCourier, assigned);
  }

  @Test
  public void shouldPreferLessLoadedCourierWhenDistanceSimilar() {
    Courier busyCourier = makeCourier("Busy", 37.8045, -122.2713);
    Courier idleCourier = makeCourier("Idle", 37.8046, -122.2714);

    addFakeDeliveries(busyCourier, 4);

    Courier assigned = assignCourier(Arrays.asList(busyCourier, idleCourier), pickup);

    assertEquals(idleCourier, assigned);
  }

  @Test
  public void shouldFallbackToLoadBalancingWhenNoLocations() {
    Address noLocationAddr = new Address("1 Main St", null, "Oakland", "CA", "94612");
    Courier c1 = makeCourierNoLocation("C1");
    Courier c2 = makeCourierNoLocation("C2");
    addFakeDeliveries(c1, 3);

    Courier assigned = assignCourier(Arrays.asList(c1, c2), noLocationAddr);

    assertEquals(c2, assigned);
  }

  @Test
  public void shouldSkipCouriersAtMaxCapacity() {
    Courier maxedCourier = makeCourier("Maxed", 37.8045, -122.2713);
    Courier availableCourier = makeCourier("Available", 37.9000, -122.4000);

    addFakeDeliveries(maxedCourier, 5);

    Courier assigned = assignCourier(Arrays.asList(maxedCourier, availableCourier), pickup);

    assertEquals(availableCourier, assigned);
  }

  @Test
  public void shouldHandleSingleCourier() {
    Courier onlyCourier = makeCourier("Only", 37.8050, -122.2720);

    Courier assigned = assignCourier(Collections.singletonList(onlyCourier), pickup);

    assertEquals(onlyCourier, assigned);
  }

  @Test
  public void shouldCalculateHaversineDistanceCorrectly() {
    double distance = DistanceOptimizedCourierAssignmentStrategy.haversineDistance(
            37.7749, -122.4194, 37.8044, -122.2712);
    assertTrue("Distance should be roughly 13km (SF to Oakland)", distance > 12 && distance < 15);
  }

  @Test
  public void shouldEstimateDeliveryMinutesCorrectly() {
    double minutes = DistanceOptimizedCourierAssignmentStrategy.estimateDeliveryMinutes(5.0);
    assertTrue("5km delivery should take roughly 15 minutes", minutes > 14 && minutes < 16);
  }

  @Test
  public void shouldAssignAmongMixOfLocatedAndUnlocated() {
    Courier locatedNear = makeCourier("Near", 37.8045, -122.2713);
    Courier unlocated = makeCourierNoLocation("NoLoc");

    Courier assigned = assignCourier(Arrays.asList(locatedNear, unlocated), pickup);

    assertEquals(locatedNear, assigned);
  }

  private Courier makeCourier(String name, double lat, double lng) {
    Address addr = new Address("Test St", null, "Oakland", "CA", "94612", lat, lng);
    Courier courier = new Courier(new PersonName(name, "Test"), addr);
    courier.updateLocation(lat, lng);
    courier.noteAvailable();
    return courier;
  }

  private Courier makeCourierNoLocation(String name) {
    Address addr = new Address("Test St", null, "Oakland", "CA", "94612");
    Courier courier = new Courier(new PersonName(name, "Test"), addr);
    courier.noteAvailable();
    return courier;
  }

  private void addFakeDeliveries(Courier courier, int count) {
    for (int i = 0; i < count; i++) {
      courier.addAction(Action.makePickup(1000L + i));
    }
  }

  private Courier assignCourier(List<Courier> couriers, Address pickup) {
    return strategy.assignCourier(couriers, pickup.getLatitude(), pickup.getLongitude());
  }
}
