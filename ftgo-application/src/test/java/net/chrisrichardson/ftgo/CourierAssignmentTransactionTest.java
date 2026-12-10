package net.chrisrichardson.ftgo;

import net.chrisrichardson.ftgo.common.Address;
import net.chrisrichardson.ftgo.common.PersonName;
import net.chrisrichardson.ftgo.domain.Courier;
import net.chrisrichardson.ftgo.domain.CourierRepository;
import net.chrisrichardson.ftgo.domain.Order;
import net.chrisrichardson.ftgo.domain.OrderRepository;
import net.chrisrichardson.ftgo.domain.Restaurant;
import net.chrisrichardson.ftgo.domain.RestaurantMenu;
import net.chrisrichardson.ftgo.orderservice.domain.OrderService;
import net.chrisrichardson.ftgo.restaurantservice.domain.RestaurantRepository;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

@RunWith(SpringRunner.class)
@SpringBootTest(classes = FtgoApplicationTest.Config.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class CourierAssignmentTransactionTest {
  @Autowired private RestaurantRepository restaurants;
  @Autowired private CourierRepository couriers;
  @Autowired private OrderRepository orders;
  @Autowired private OrderService orderService;
  @Autowired private PlatformTransactionManager transactionManager;
  @Autowired private EntityManager entityManager;
  @Autowired private JdbcTemplate jdbc;

  @Test
  public void shouldRollBackOrderAcceptanceAndCourierActionsTogether() {
    Address address = new Address("1 Main St", null, "Oakland", "CA", "94612");
    Restaurant restaurant = restaurants.save(new Restaurant("Rollback Test", address,
            new RestaurantMenu(Collections.emptyList())));
    Courier courier = couriers.save(new Courier(new PersonName("Rollback", "Courier"), address));
    long courierId = courier.getId();
    long orderId = orders.save(new Order(1L, restaurant, Collections.emptyList())).getId();
    LocalDateTime readyBy = LocalDateTime.now().withNano(0).plusHours(1);

    try {
      new TransactionTemplate(transactionManager).execute(status -> {
        jdbc.update("update courier set available = (id = ?)", courierId);
        orderService.accept(orderId, readyBy);
        entityManager.flush();

        assertEquals("ACCEPTED", orderState(orderId));
        assertEquals(Long.valueOf(courierId), assignedCourier(orderId));
        assertEquals(2, actionCount(orderId, courierId));
        assertEquals(readyBy.plusMinutes(30), jdbc.queryForObject(
                "select time from courier_actions where order_id = ? and courier_id = ? and type = 'DROPOFF'",
                java.sql.Timestamp.class, orderId, courierId).toLocalDateTime());
        status.setRollbackOnly();
        return null;
      });

      assertEquals("APPROVED", orderState(orderId));
      assertNull(assignedCourier(orderId));
      assertEquals(0, actionCount(orderId, courierId));
    } finally {
      orders.deleteById(orderId);
      couriers.deleteById(courierId);
      restaurants.deleteById(restaurant.getId());
    }
  }

  private String orderState(long orderId) {
    return jdbc.queryForObject("select order_state from orders where id = ?", String.class, orderId);
  }

  private Long assignedCourier(long orderId) {
    return jdbc.queryForObject("select assigned_courier_id from orders where id = ?", Long.class, orderId);
  }

  private int actionCount(long orderId, long courierId) {
    return jdbc.queryForObject("select count(*) from courier_actions where order_id = ? and courier_id = ?",
            Integer.class, orderId, courierId);
  }
}
