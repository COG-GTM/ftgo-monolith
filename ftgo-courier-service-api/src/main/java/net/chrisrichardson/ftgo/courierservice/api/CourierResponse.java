package net.chrisrichardson.ftgo.courierservice.api;

import io.swagger.annotations.ApiModel;
import net.chrisrichardson.ftgo.common.api.web.DeliveryActionResponse;
import net.chrisrichardson.ftgo.common.api.web.PersonNameResponse;

import java.time.LocalDateTime;
import java.util.List;

@ApiModel("Courier")
public class CourierResponse {
  private Long id;
  private PersonNameResponse name;
  private Address address;
  private Plan plan;
  private boolean available;
  private Double currentLatitude;
  private Double currentLongitude;
  private LocalDateTime lastLocationUpdate;
  private int activeDeliveryCount;

  private CourierResponse() {
  }

  public CourierResponse(Long id, PersonNameResponse name, Address address, Plan plan,
                         boolean available, Double currentLatitude, Double currentLongitude,
                         LocalDateTime lastLocationUpdate, int activeDeliveryCount) {
    this.id = id;
    this.name = name;
    this.address = address;
    this.plan = plan;
    this.available = available;
    this.currentLatitude = currentLatitude;
    this.currentLongitude = currentLongitude;
    this.lastLocationUpdate = lastLocationUpdate;
    this.activeDeliveryCount = activeDeliveryCount;
  }

  public Long getId() {
    return id;
  }

  public PersonNameResponse getName() {
    return name;
  }

  public Address getAddress() {
    return address;
  }

  public Plan getPlan() {
    return plan;
  }

  public boolean isAvailable() {
    return available;
  }

  public Double getCurrentLatitude() {
    return currentLatitude;
  }

  public Double getCurrentLongitude() {
    return currentLongitude;
  }

  public LocalDateTime getLastLocationUpdate() {
    return lastLocationUpdate;
  }

  public int getActiveDeliveryCount() {
    return activeDeliveryCount;
  }

  public static class Address {
    private String street1;
    private String street2;
    private String city;
    private String state;
    private String zip;
    private Double latitude;
    private Double longitude;

    private Address() {
    }

    public Address(String street1, String street2, String city, String state, String zip,
                   Double latitude, Double longitude) {
      this.street1 = street1;
      this.street2 = street2;
      this.city = city;
      this.state = state;
      this.zip = zip;
      this.latitude = latitude;
      this.longitude = longitude;
    }

    public String getStreet1() {
      return street1;
    }

    public String getStreet2() {
      return street2;
    }

    public String getCity() {
      return city;
    }

    public String getState() {
      return state;
    }

    public String getZip() {
      return zip;
    }

    public Double getLatitude() {
      return latitude;
    }

    public Double getLongitude() {
      return longitude;
    }
  }

  public static class Plan {
    private List<DeliveryActionResponse> actions;

    private Plan() {
    }

    public Plan(List<DeliveryActionResponse> actions) {
      this.actions = actions;
    }

    public List<DeliveryActionResponse> getActions() {
      return actions;
    }
  }
}
