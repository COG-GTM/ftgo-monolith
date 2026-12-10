package net.chrisrichardson.ftgo.courierservice.domain;

import net.chrisrichardson.ftgo.common.Address;
import net.chrisrichardson.ftgo.common.PersonName;
import net.chrisrichardson.ftgo.courierservice.api.delivery.CourierAssignment;
import net.chrisrichardson.ftgo.courierservice.api.delivery.CourierDeliveryReader;
import net.chrisrichardson.ftgo.courierservice.api.delivery.DeliveryActions;
import net.chrisrichardson.ftgo.courierservice.api.delivery.DeliveryActions.DeliveryAction.Type;
import net.chrisrichardson.ftgo.domain.Courier;
import net.chrisrichardson.ftgo.domain.CourierRepository;
import org.junit.Test;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Optional;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.util.ReflectionTestUtils.setField;

public class LocalCourierDeliveryPortsTest {
  @Test
  public void shouldScheduleWithClosestAvailableCourierAndReadOnlyTheRequestedDelivery() {
    CourierRepository repository = mock(CourierRepository.class);
    Courier near = makeCourier(1L, 37.8044, -122.2712);
    Courier far = makeCourier(2L, 37.9000, -122.4000);
    when(repository.findAllAvailable()).thenReturn(Arrays.asList(far, near));
    when(repository.findById(1L)).thenReturn(Optional.of(near));
    CourierAssignment assignment = new LocalCourierAssignment(repository,
            new DistanceOptimizedCourierAssignmentStrategy());
    CourierDeliveryReader reader = new LocalCourierDeliveryReader(repository);
    LocalDateTime readyBy = LocalDateTime.now().plusHours(1);

    assertEquals(1L, assignment.scheduleDelivery(101L, 37.8044, -122.2712, readyBy));
    assertEquals(1L, assignment.scheduleDelivery(102L, 37.8044, -122.2712, readyBy.plusHours(1)));

    DeliveryActions delivery = reader.readDelivery(1L, 101L);
    assertEquals(2, delivery.getActions().size());
    assertEquals(Type.PICKUP, delivery.getActions().get(0).getType());
    assertNull(delivery.getActions().get(0).getTime());
    assertEquals(Type.DROPOFF, delivery.getActions().get(1).getType());
    assertEquals(readyBy.plusMinutes(15), delivery.getActions().get(1).getTime());
    assertEquals(readyBy.plusMinutes(15), delivery.getEstimatedDeliveryTime());
    assertTrue(far.getPlan().getActions().isEmpty());

    DeliveryActions absentDelivery = reader.readDelivery(1L, 103L);
    assertTrue(absentDelivery.getActions().isEmpty());
    assertNull(absentDelivery.getEstimatedDeliveryTime());
  }

  private Courier makeCourier(long id, double latitude, double longitude) {
    Courier courier = new Courier(new PersonName("Test", "Courier"),
            new Address("1 Main St", null, "Oakland", "CA", "94612", latitude, longitude));
    courier.noteAvailable();
    setField(courier, "id", id);
    return courier;
  }
}
