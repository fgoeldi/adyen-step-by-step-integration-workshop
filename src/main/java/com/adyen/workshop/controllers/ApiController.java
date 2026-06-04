package com.adyen.workshop.controllers;

import com.adyen.model.RequestOptions;
import com.adyen.model.checkout.*;
import com.adyen.workshop.configurations.ApplicationConfiguration;
import com.adyen.service.checkout.PaymentsApi;
import com.adyen.service.exception.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.view.RedirectView;

import com.adyen.model.recurring.DisableRequest;
import com.adyen.service.RecurringApi;
import com.adyen.workshop.util.Storage;



import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.adyen.service.checkout.ModificationsApi;

import com.adyen.model.checkout.PaymentAmountUpdateRequest;
import com.adyen.model.checkout.PaymentAmountUpdateResponse;

import com.adyen.model.checkout.PaymentCaptureRequest;
import com.adyen.model.checkout.PaymentCaptureResponse;

import com.adyen.model.checkout.PaymentCancelRequest;
import com.adyen.model.checkout.PaymentCancelResponse;
import com.adyen.model.checkout.PaymentRefundRequest;
import com.adyen.model.checkout.PaymentRefundResponse;




/**
 * REST controller for using the Adyen payments API.
 */
@RestController
public class ApiController {
    private final Logger log = LoggerFactory.getLogger(ApiController.class);

    private final ApplicationConfiguration applicationConfiguration;
    private final PaymentsApi paymentsApi;
    private final RecurringApi recurringApi;
    private final ModificationsApi modificationsApi;

    public ApiController(ApplicationConfiguration applicationConfiguration, PaymentsApi paymentsApi, RecurringApi recurringApi, ModificationsApi modificationsApi) {
      this.applicationConfiguration = applicationConfiguration;
      this.paymentsApi = paymentsApi;
      this.recurringApi = recurringApi;
      this.modificationsApi = modificationsApi;
    }


    // Step 0
    @GetMapping("/hello-world")
    public ResponseEntity<String> helloWorld() throws Exception {
        return ResponseEntity.ok().body("This is the 'Hello World' from the workshop - You've successfully finished step 0!");
    }

    // Step 7
    @PostMapping("/api/paymentMethods")
    public ResponseEntity<PaymentMethodsResponse> paymentMethods() throws IOException, ApiException {
        var paymentMethodsRequest = new PaymentMethodsRequest();
        paymentMethodsRequest.setMerchantAccount(applicationConfiguration.getAdyenMerchantAccount());

        log.info("Retrieving available Payment Methods from Adyen {}", paymentMethodsRequest);
        var response = paymentsApi.paymentMethods(paymentMethodsRequest);
        log.info("Payment Methods response from Adyen {}", response);
        return ResponseEntity.ok().body(response);
    }

    // Step 9 - Implement the /payments call to Adyen.
    @PostMapping("/api/payments")
    public ResponseEntity<PaymentResponse> payments(@RequestBody PaymentRequest body) throws IOException, ApiException {
        var paymentRequest = new PaymentRequest();

        var amount = new Amount()
                .currency("EUR")
                .value(9998L);
        paymentRequest.setAmount(amount);
        paymentRequest.setMerchantAccount(applicationConfiguration.getAdyenMerchantAccount());
        paymentRequest.setChannel(PaymentRequest.ChannelEnum.WEB);

        paymentRequest.setPaymentMethod(body.getPaymentMethod());

        var orderRef = UUID.randomUUID().toString();
        paymentRequest.setReference(orderRef);
        // The returnUrl field basically means: Once done with the payment, where should the application redirect you?
        paymentRequest.setReturnUrl("hhttps://zany-carnival-q64rq7vq65c4q59-8080.app.github.dev/handleShopperRedirect");


        // Step 12 3DS2 Redirect - Add the following additional parameters to your existing payment request for 3DS2 Redirect:
        // Note: Visa requires additional properties to be sent in the request, see documentation for Redirect 3DS2: https://docs.adyen.com/online-payments/3d-secure/redirect-3ds2/web-drop-in/#make-a-payment
        var authenticationData = new AuthenticationData();
        authenticationData.setAttemptAuthentication(AuthenticationData.AttemptAuthenticationEnum.ALWAYS);
        paymentRequest.setAuthenticationData(authenticationData);

        // Change the following lines, if you want to enable the Native 3DS2 flow:
        // Note: Visa requires additional properties to be sent in the request, see documentation for Native 3DS2: https://docs.adyen.com/online-payments/3d-secure/native-3ds2/web-drop-in/#make-a-payment
        //authenticationData.setThreeDSRequestData(new ThreeDSRequestData().nativeThreeDS(ThreeDSRequestData.NativeThreeDSEnum.PREFERRED));
        //paymentRequest.setAuthenticationData(authenticationData);

        paymentRequest.setOrigin("https://zany-carnival-q64rq7vq65c4q59-8080.app.github.dev/");
        paymentRequest.setBrowserInfo(body.getBrowserInfo());
        paymentRequest.setShopperIP("192.168.0.1");
        paymentRequest.setShopperInteraction(PaymentRequest.ShopperInteractionEnum.ECOMMERCE);

        var billingAddress = new BillingAddress();
        billingAddress.setCity("Amsterdam");
        billingAddress.setCountry("NL");
        billingAddress.setPostalCode("1012KK");
        billingAddress.setStreet("Rokin");
        billingAddress.setHouseNumberOrName("49");
        paymentRequest.setBillingAddress(billingAddress);
        paymentRequest.shopperEmail("youremail@email.com");

        //adding line items for klarna
        LineItem lineItem1 = new LineItem()
                .quantity(1L)
                .taxPercentage(2100L)
                .imageUrl("URL_TO_PICTURE_OF_PURCHASED_ITEM")
                .description("Shoes")
                .id("Item #1")
                .amountIncludingTax(400L)
                .productUrl("URL_TO_PURCHASED_ITEM");

        LineItem lineItem2 = new LineItem()
                .quantity(2L)
                .taxPercentage(2100L)
                .imageUrl("URL_TO_PICTURE_OF_PURCHASED_ITEM")
                .description("Socks")
                .id("Item #2")
                .amountIncludingTax(300L)
                .productUrl("URL_TO_PURCHASED_ITEM");

        paymentRequest.setLineItems(Arrays.asList(lineItem1, lineItem2));

        // Step 11 - Optionally add the idempotency key
        var requestOptions = new RequestOptions();
        requestOptions.setIdempotencyKey(UUID.randomUUID().toString());

        log.info("PaymentsRequest {}", paymentRequest);
        var response = paymentsApi.payments(paymentRequest, requestOptions); // add RequestOptions here
        log.info("PaymentsResponse {}", response);

        return ResponseEntity.ok().body(response);
    }

    // Subscription Step 1 - Zero-auth payment to tokenize a card
  @PostMapping("/api/subscription-create")
  public ResponseEntity<PaymentResponse> subscriptionCreate(@RequestBody PaymentRequest body) throws IOException, ApiException {
      var paymentRequest = new PaymentRequest();

      // Zero-auth: amount is 0 — we're not charging, just tokenizing
      var amount = new Amount()
              .currency("EUR")
              .value(0L);
      paymentRequest.setAmount(amount);
      paymentRequest.setMerchantAccount(applicationConfiguration.getAdyenMerchantAccount());
      paymentRequest.setChannel(PaymentRequest.ChannelEnum.WEB);

      // Pass the card details from the Drop-in frontend
      paymentRequest.setPaymentMethod(body.getPaymentMethod());

      var orderRef = UUID.randomUUID().toString();
      paymentRequest.setReference(orderRef);
      paymentRequest.setReturnUrl("hhttps://zany-carnival-q64rq7vq65c4q59-8080.app.github.dev/handleShopperRedirect");

      // === THE THREE TOKENIZATION FIELDS ===

      // 1. shopperReference: YOUR unique ID for this shopper
      //    Adyen ties ALL stored tokens to this reference.
      //    You MUST use the same value later when charging them.
      paymentRequest.setShopperReference("shopper_" + UUID.randomUUID().toString());

      // 2. recurringProcessingModel: tells Adyen HOW you'll use the token
      //    SUBSCRIPTION = fixed-schedule merchant-initiated charges
      paymentRequest.setRecurringProcessingModel(PaymentRequest.RecurringProcessingModelEnum.SUBSCRIPTION);

      // 3. storePaymentMethod: tells Adyen to actually save the card
      paymentRequest.setStorePaymentMethod(true);

      // Shopper-initiated (they're entering the card right now)
      paymentRequest.setShopperInteraction(PaymentRequest.ShopperInteractionEnum.ECOMMERCE);

      // 3DS fields (same as your regular payments)
      var authenticationData = new AuthenticationData();
      authenticationData.setAttemptAuthentication(AuthenticationData.AttemptAuthenticationEnum.ALWAYS);
      paymentRequest.setAuthenticationData(authenticationData);

      paymentRequest.setOrigin("hhttps://zany-carnival-q64rq7vq65c4q59-8080.app.github.dev/");
      paymentRequest.setBrowserInfo(body.getBrowserInfo());
      paymentRequest.setShopperIP("192.168.0.1");

      var requestOptions = new RequestOptions();
      requestOptions.setIdempotencyKey(UUID.randomUUID().toString());

      log.info("SubscriptionCreateRequest {}", paymentRequest);
      var response = paymentsApi.payments(paymentRequest, requestOptions);
      log.info("SubscriptionCreateResponse {}", response);

      return ResponseEntity.ok().body(response);
    }



    // Step 13 - Handle details call (triggered after the Native 3DS2 flow, called from the frontend in step 14)
    @PostMapping("/api/payments/details")
    public ResponseEntity<PaymentDetailsResponse> paymentsDetails(@RequestBody PaymentDetailsRequest detailsRequest) throws IOException, ApiException
    {
        log.info("PaymentDetailsRequest {}", detailsRequest);
        log.info("---------- api details ------");
        var response = paymentsApi.paymentsDetails(detailsRequest);
        log.info("PaymentDetailsResponse {}", response);
        return ResponseEntity.ok().body(response);
    }

    // Step 14 - Handle Redirect 3DS2 during payment.
    @GetMapping("/handleShopperRedirect")
    public RedirectView redirect(@RequestParam(required = false) String payload, @RequestParam(required = false) String redirectResult) throws IOException, ApiException {
        log.info("------ handleShopperRedirect ------");
        var paymentDetailsRequest = new PaymentDetailsRequest();
        PaymentCompletionDetails paymentCompletionDetails = new PaymentCompletionDetails();

        // Handle redirect result or payload
        if (redirectResult != null && !redirectResult.isEmpty()) {
            // For redirect, you are redirected to an Adyen domain to complete the 3DS2 challenge
            // After completing the 3DS2 challenge, you get the redirect result from Adyen in the returnUrl
            // We then pass on the redirectResult
            paymentCompletionDetails.redirectResult(redirectResult);
        } else if (payload != null && !payload.isEmpty()) {
            paymentCompletionDetails.payload(payload);
        }

        paymentDetailsRequest.setDetails(paymentCompletionDetails);

        var paymentsDetailsResponse = paymentsApi.paymentsDetails(paymentDetailsRequest);
        log.info("PaymentsDetailsResponse {}", paymentsDetailsResponse);

        // Handle response and redirect user accordingly
        var redirectURL = "https://zany-carnival-q64rq7vq65c4q59-8080.app.github.dev/result/"; // Update your url here by replacing `http://localhost:8080` with where your application is hosted (if needed)
        switch (paymentsDetailsResponse.getResultCode()) {
            case AUTHORISED:
                redirectURL += "success";
                break;
            case PENDING:
            case RECEIVED:
                redirectURL += "pending";
                break;
            case REFUSED:
                redirectURL += "failed";
                break;
            default:
                redirectURL += "error";
                break;
        }
        return new RedirectView(redirectURL + "?reason=" + paymentsDetailsResponse.getResultCode());
    }

    @PostMapping("/api/subscription-payment")                                                                                                                                                                             
    public ResponseEntity<PaymentResponse> subscriptionPayment(@RequestBody Map<String, String> body) throws IOException, ApiException {
      var paymentRequest = new PaymentRequest();

      // Actual charge amount (e.g., €11.99 monthly subscription)
      var amount = new Amount()
              .currency("EUR")
              .value(1199L);
      paymentRequest.setAmount(amount);
      paymentRequest.setMerchantAccount(applicationConfiguration.getAdyenMerchantAccount());

      var orderRef = UUID.randomUUID().toString();
      paymentRequest.setReference(orderRef);

      // The token from the webhook
      String recurringDetailReference = body.get("recurringDetailReference");
      // The same shopperReference used during tokenization
      String shopperReference = body.get("shopperReference");

      paymentRequest.setShopperReference(shopperReference);

      // CONTAUTH = merchant-initiated, shopper is NOT present
      paymentRequest.setShopperInteraction(PaymentRequest.ShopperInteractionEnum.CONTAUTH);
      paymentRequest.setRecurringProcessingModel(PaymentRequest.RecurringProcessingModelEnum.SUBSCRIPTION);

      // Wrap the token in StoredPaymentMethodDetails
      paymentRequest.setPaymentMethod(
              new CheckoutPaymentMethod(
                      new StoredPaymentMethodDetails()
                              .storedPaymentMethodId(recurringDetailReference)
              )
      );

      var requestOptions = new RequestOptions();
      requestOptions.setIdempotencyKey(UUID.randomUUID().toString());

      log.info("SubscriptionPaymentRequest — token: {}, shopper: {}", recurringDetailReference, shopperReference);
      var response = paymentsApi.payments(paymentRequest, requestOptions);
      log.info("SubscriptionPaymentResponse {}", response);

      return ResponseEntity.ok().body(response);
  }

  @PostMapping("/api/subscriptions-cancel")
  public ResponseEntity<Map<String, String>> subscriptionsCancel(@RequestBody Map<String, String> body) throws IOException, ApiException {
      String recurringDetailReference = body.get("recurringDetailReference");
      String shopperReference = body.get("shopperReference");

      var disableRequest = new DisableRequest();
      disableRequest.setMerchantAccount(applicationConfiguration.getAdyenMerchantAccount());
      disableRequest.setShopperReference(shopperReference);
      disableRequest.setRecurringDetailReference(recurringDetailReference);

      log.info("DisableRequest — token: {}, shopper: {}", recurringDetailReference, shopperReference);
      var response = recurringApi.disable(disableRequest);
      log.info("DisableResponse {}", response);

      // Remove from in-memory storage
      Storage.remove(recurringDetailReference, shopperReference);

      return ResponseEntity.ok().body(Map.of("status", "disabled", "token", recurringDetailReference));
  }


  // Preauth Step 1 - Pre-authorise a payment (reserve funds, don't capture)
  @PostMapping("/api/preauthorisation")                                                                                                                                                                                 
  public ResponseEntity<PaymentResponse> preauthorisation(@RequestBody PaymentRequest body) throws IOException, ApiException {
      var paymentRequest = new PaymentRequest();

      var amount = new Amount()
              .currency("EUR")
              .value(24999L); // €249.99 — the initial reservation amount
      paymentRequest.setAmount(amount);
      paymentRequest.setMerchantAccount(applicationConfiguration.getAdyenMerchantAccount());
      paymentRequest.setChannel(PaymentRequest.ChannelEnum.WEB);

      paymentRequest.setPaymentMethod(body.getPaymentMethod());

      var orderRef = UUID.randomUUID().toString();
      paymentRequest.setReference(orderRef);
      paymentRequest.setReturnUrl("https://zany-carnival-q64rq7vq65c4q59-8080.app.github.dev/handleShopperRedirect");

      // THE KEY FIELD — tells Adyen this is a pre-authorisation, not a final auth
      paymentRequest.setAdditionalData(new HashMap<>() {{
          put("authorisationType", "PreAuth");
      }});

      // 3DS fields
      var authenticationData = new AuthenticationData();
      authenticationData.setAttemptAuthentication(AuthenticationData.AttemptAuthenticationEnum.ALWAYS);
      paymentRequest.setAuthenticationData(authenticationData);

      paymentRequest.setOrigin("https://zany-carnival-q64rq7vq65c4q59-8080.app.github.dev");
      paymentRequest.setBrowserInfo(body.getBrowserInfo());
      paymentRequest.setShopperIP("192.168.0.1");
      paymentRequest.setShopperInteraction(PaymentRequest.ShopperInteractionEnum.ECOMMERCE);

      var billingAddress = new BillingAddress();
      billingAddress.setCity("Amsterdam");
      billingAddress.setCountry("NL");
      billingAddress.setPostalCode("1012KK");
      billingAddress.setStreet("Rokin");
      billingAddress.setHouseNumberOrName("49");
      paymentRequest.setBillingAddress(billingAddress);

      var requestOptions = new RequestOptions();
      requestOptions.setIdempotencyKey(UUID.randomUUID().toString());

      log.info("PreauthorisationRequest {}", paymentRequest);
      var response = paymentsApi.payments(paymentRequest, requestOptions);
      log.info("PreauthorisationResponse — pspReference: {}, resultCode: {}", response.getPspReference(), response.getResultCode());

      return ResponseEntity.ok().body(response);
  }


  // Preauth Step 2 - Adjust the pre-authorised amount
  @PostMapping("/api/modify-amount")
  public ResponseEntity<PaymentAmountUpdateResponse> modifyAmount(@RequestBody Map<String, String> body) throws IOException, ApiException {
      String pspReference = body.get("pspReference");
      Long newAmount = Long.parseLong(body.get("amount")); // new total in minor units

      var request = new PaymentAmountUpdateRequest();
      request.setMerchantAccount(applicationConfiguration.getAdyenMerchantAccount());
      request.setReference(UUID.randomUUID().toString());
      request.setAmount(new Amount().currency("EUR").value(newAmount));
      request.setIndustryUsage(PaymentAmountUpdateRequest.IndustryUsageEnum.DELAYEDCHARGE);

      log.info("ModifyAmountRequest — pspReference: {}, newAmount: {}", pspReference, newAmount);
      var response = modificationsApi.updateAuthorisedAmount(pspReference, request);
      log.info("ModifyAmountResponse {}", response);

      return ResponseEntity.ok().body(response);
  }

  @PostMapping("/api/capture")
  public ResponseEntity<PaymentCaptureResponse> capture(@RequestBody Map<String, String> body) throws IOException, ApiException {
      String pspReference = body.get("pspReference");
      Long captureAmount = Long.parseLong(body.get("amount")); // amount to capture in minor units

      var request = new PaymentCaptureRequest();
      request.setMerchantAccount(applicationConfiguration.getAdyenMerchantAccount());
      request.setReference(UUID.randomUUID().toString());
      request.setAmount(new Amount().currency("EUR").value(captureAmount));

      log.info("CaptureRequest — pspReference: {}, amount: {}", pspReference, captureAmount);
      var response = modificationsApi.captureAuthorisedPayment(pspReference, request);
      log.info("CaptureResponse {}", response);

      return ResponseEntity.ok().body(response);
  }

  // Preauth Step 4 - Cancel (void) a pre-authorised payment before capture
  @PostMapping("/api/cancel")                                                                                                                                                                                           
  public ResponseEntity<PaymentCancelResponse> cancel(@RequestBody Map<String, String> body) throws IOException, ApiException {
      String pspReference = body.get("pspReference");                                                                                                                                                                   

      var request = new PaymentCancelRequest();
      request.setMerchantAccount(applicationConfiguration.getAdyenMerchantAccount());
      request.setReference(UUID.randomUUID().toString());

      log.info("CancelRequest — pspReference: {}", pspReference);
      var response = modificationsApi.cancelAuthorisedPaymentByPspReference(pspReference, request);
      log.info("CancelResponse {}", response);

      return ResponseEntity.ok().body(response);
  }

  // Preauth Step 5 - Refund a captured payment
  @PostMapping("/api/refund")
  public ResponseEntity<PaymentRefundResponse> refund(@RequestBody Map<String, String> body) throws IOException, ApiException {
      String pspReference = body.get("pspReference");
      Long refundAmount = Long.parseLong(body.get("amount")); // amount to refund in minor units

      var request = new PaymentRefundRequest();
      request.setMerchantAccount(applicationConfiguration.getAdyenMerchantAccount());
      request.setReference(UUID.randomUUID().toString());
      request.setAmount(new Amount().currency("EUR").value(refundAmount));

      log.info("RefundRequest — pspReference: {}, amount: {}", pspReference, refundAmount);
      var response = modificationsApi.refundCapturedPayment(pspReference, request);
      log.info("RefundResponse {}", response);

      return ResponseEntity.ok().body(response);
  }

}
