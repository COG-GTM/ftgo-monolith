package net.chrisrichardson.ftgo.common.api.web;

import io.swagger.annotations.ApiModel;

import java.time.LocalDateTime;

@ApiModel("ApiRequestLog")
public class ApiRequestLogResponse {
  private Long id;
  private String correlationId;
  private String httpMethod;
  private String requestUri;
  private String queryString;
  private Integer responseStatus;
  private Long durationMs;
  private String remoteAddr;
  private String userAgent;
  private String errorMessage;
  private LocalDateTime requestTimestamp;

  private ApiRequestLogResponse() {
  }

  public ApiRequestLogResponse(Long id, String correlationId, String httpMethod, String requestUri,
                               String queryString, Integer responseStatus, Long durationMs,
                               String remoteAddr, String userAgent, String errorMessage,
                               LocalDateTime requestTimestamp) {
    this.id = id;
    this.correlationId = correlationId;
    this.httpMethod = httpMethod;
    this.requestUri = requestUri;
    this.queryString = queryString;
    this.responseStatus = responseStatus;
    this.durationMs = durationMs;
    this.remoteAddr = remoteAddr;
    this.userAgent = userAgent;
    this.errorMessage = errorMessage;
    this.requestTimestamp = requestTimestamp;
  }

  public Long getId() {
    return id;
  }

  public String getCorrelationId() {
    return correlationId;
  }

  public String getHttpMethod() {
    return httpMethod;
  }

  public String getRequestUri() {
    return requestUri;
  }

  public String getQueryString() {
    return queryString;
  }

  public Integer getResponseStatus() {
    return responseStatus;
  }

  public Long getDurationMs() {
    return durationMs;
  }

  public String getRemoteAddr() {
    return remoteAddr;
  }

  public String getUserAgent() {
    return userAgent;
  }

  public String getErrorMessage() {
    return errorMessage;
  }

  public LocalDateTime getRequestTimestamp() {
    return requestTimestamp;
  }
}
