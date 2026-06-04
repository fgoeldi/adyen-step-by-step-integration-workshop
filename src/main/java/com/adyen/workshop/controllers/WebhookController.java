package com.adyen.workshop.controllers;

import com.adyen.model.notification.NotificationRequest;
import com.adyen.model.notification.NotificationRequestItem;
import com.adyen.util.HMACValidator;
import com.adyen.workshop.configurations.ApplicationConfiguration;
import org.apache.coyote.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.adyen.workshop.util.Storage;

import java.io.IOException;
import java.security.SignatureException;

/**
 * REST controller for receiving Adyen webhook notifications
 */
@RestController
public class WebhookController {
    private final Logger log = LoggerFactory.getLogger(WebhookController.class);

    private final ApplicationConfiguration applicationConfiguration;

    private final HMACValidator hmacValidator;

    @Autowired
    public WebhookController(ApplicationConfiguration applicationConfiguration, HMACValidator hmacValidator) {
        this.applicationConfiguration = applicationConfiguration;
        this.hmacValidator = hmacValidator;
    }

    // Step 16 - Validate the HMAC signature using the ADYEN_HMAC_KEY
  @PostMapping("/webhooks")
  public ResponseEntity<String> webhooks(@RequestBody String json) throws Exception {
      log.info("Received: {}", json);
      var notificationRequest = NotificationRequest.fromJson(json);
      var notificationRequestItem = notificationRequest.getNotificationItems().stream().findFirst();

      try {
          NotificationRequestItem item = notificationRequestItem.get();

          // Validate HMAC
          if (!hmacValidator.validateHMAC(item, this.applicationConfiguration.getAdyenHmacKey())) {
              log.warn("Could not validate HMAC signature for incoming webhook message: {}", item);
              return ResponseEntity.unprocessableEntity().build();
          }

          // Route based on event type
          if (item.isSuccess()) {
              if (item.getEventCode().equals("RECURRING_CONTRACT")
                      && item.getAdditionalData() != null
                      && item.getAdditionalData().get("recurring.shopperReference") != null) {

                  String token = item.getAdditionalData().get("recurring.recurringDetailReference");
                  String shopperRef = item.getAdditionalData().get("recurring.shopperReference");
                  log.info(">>> TOKEN RECEIVED — recurringDetailReference: {}, shopperReference: {}", token, shopperRef);

                  Storage.add(token, item.getPaymentMethod(), shopperRef);

              } else if (item.getEventCode().equals("AUTHORISATION")) {
                  log.info("Payment authorized — pspReference: {}", item.getPspReference());

                    // The token can also arrive inside an AUTHORISATION event
                    if (item.getAdditionalData() != null
                            && item.getAdditionalData().get("recurring.recurringDetailReference") != null) {

                        String token = item.getAdditionalData().get("recurring.recurringDetailReference");
                        String shopperRef = item.getAdditionalData().get("recurring.shopperReference");
                        log.info(">>> TOKEN RECEIVED — recurringDetailReference: {}, shopperReference: {}", token, shopperRef);

                        Storage.add(token, item.getPaymentMethod(), shopperRef);
                    }
              } else if (item.getEventCode().equals("AUTHORISATION_ADJUSTMENT")) {
                log.info("Authorisation adjusted — pspReference: {}, amount: {} {}", item.getPspReference(), item.getAmount().getValue(), item.getAmount().getCurrency());

                } else if (item.getEventCode().equals("CAPTURE")) {
                    log.info("Payment captured — pspReference: {}, amount: {} {}",
                            item.getPspReference(), item.getAmount().getValue(), item.getAmount().getCurrency());

                } else if (item.getEventCode().equals("CAPTURE_FAILED")) {
                    log.error("Capture FAILED — pspReference: {}, reason: {}", item.getPspReference(), item.getReason());

                } else if (item.getEventCode().equals("CANCELLATION")) {
                    log.info("Payment cancelled — pspReference: {}", item.getPspReference());

                } else if (item.getEventCode().equals("TECHNICAL_CANCEL")) {
                    log.info("Technical cancel — pspReference: {}", item.getPspReference());

                } else if (item.getEventCode().equals("REFUND")) {
                    log.info("Payment refunded — pspReference: {}, amount: {} {}",
                            item.getPspReference(), item.getAmount().getValue(), item.getAmount().getCurrency());

                } else if (item.getEventCode().equals("REFUND_FAILED")) {
                    log.error("Refund FAILED — pspReference: {}, reason: {}", item.getPspReference(), item.getReason());

                } else if (item.getEventCode().equals("REFUNDED_REVERSED")) {
                    log.error("Refund REVERSED — pspReference: {}, reason: {}", item.getPspReference(), item.getReason()); 
                } else {
                  log.info("Unhandled event code: {}", item.getEventCode());
                }
          } else {
              log.warn("Webhook event FAILED: {} — pspReference: {}, reason: {}",
              item.getEventCode(), item.getPspReference(), item.getReason());
          }

          return ResponseEntity.accepted().build();
      } catch (SignatureException e) {
          return ResponseEntity.unprocessableEntity().build();
      } catch (Exception e) {
          return ResponseEntity.status(500).build();
      }
  }
}