const clientKey = document.getElementById("clientKey").innerHTML;
const { AdyenCheckout, Dropin } = window.AdyenWeb;


async function startCheckout() {
    try {
        const paymentMethodsResponse = await fetch("/api/paymentMethods", {
            method: "POST",
            headers: {
                "Content-Type": "application/json",
            }
        }).then(response => response.json());

        const configuration = {
            paymentMethodsResponse: paymentMethodsResponse,
            clientKey,
            locale: "en_US",
            countryCode: 'NL',
            environment: "test",
            showPayButton: true,
            translations: {
                'en-US': {
                    'creditCard.securityCode.label': 'CVV/CVC'
                }
            },
            // Step 10 - Add the onSubmit handler by telling it what endpoint to call when the pay button is pressed.
            onSubmit: async (state, component, actions) => {
                console.info("onSubmit", state, component, actions);
                try {
                    if (state.isValid) {
                        const { action, order, resultCode } = await fetch("/api/payments", {
                            method: "POST",
                            body: state.data ? JSON.stringify(state.data) : "",
                            headers: {
                                "Content-Type": "application/json",
                            }
                        }).then(response => response.json());

                        if (!resultCode) {
                            console.warn("reject");
                            actions.reject();
                        }

                        actions.resolve({
                            resultCode,
                            action,
                            order
                        });
                    }
                } catch (error) {
                    console.error(error);
                    actions.reject();
                }
            },
            onPaymentCompleted: (result, component) => {
                console.info("onPaymentCompleted", result, component);
                handleOnPaymentCompleted(result, component);
            },
            onPaymentFailed: (result, component) => {
                console.info("onPaymentFailed", result, component);
                handleOnPaymentFailed(result, component);
            },
            onError: (error, component) => {
                console.error("onError", error.name, error.message, error.stack, component);
                window.location.href = "/result/error";
            },
            // Step 13 onAdditionalDetails(...) - Use this to finalize the Native 3DS2 authentication.
            onAdditionalDetails: async (state, component, actions) => {
                console.info("onAdditionalDetails", state, component);
                try {
                    const { resultCode } = await fetch("/api/payments/details", {
                        method: "POST",
                        body: state.data ? JSON.stringify(state.data) : "",
                        headers: {
                            "Content-Type": "application/json",
                        }
                    }).then(response => response.json());

                    if (!resultCode) {
                        console.warn("reject");
                        actions.reject();
                    }

                    actions.resolve({ resultCode });
                } catch (error) {
                    console.error(error);
                    actions.reject();
                }
            }
        };

        // Optional configuration for cards
        const paymentMethodsConfiguration = {
            card: {
                showBrandIcon: true,
                hasHolderName: true,
                holderNameRequired: true,
                name: "Credit or debit card",
                amount: {
                    value: 9998,
                    currency: "EUR",
                },
                placeholders: {
                    cardNumber: '1234 5678 9012 3456',
                    expiryDate: 'MM/YY',
                    securityCodeThreeDigits: '123',
                    securityCodeFourDigits: '1234',
                    holderName: 'Developer Relations Team'
                }
            }
        };

        // Start the AdyenCheckout and mount the element onto the `payment`-div.
        const adyenCheckout = await AdyenCheckout(configuration);
        const dropin = new Dropin(adyenCheckout, { paymentMethodsConfiguration: paymentMethodsConfiguration }).mount(document.getElementById("payment"));
    } catch (error) {
        console.error(error);
        alert("Error occurred. Look at console for details.");
    }
}

function handleOnPaymentCompleted(response) {
    switch (response.resultCode) {
        case "Authorised":
            window.location.href = "/result/success";
            break;
        case "Pending":
        case "Received":
            window.location.href = "/result/pending";
            break;
        default:
            window.location.href = "/result/error";
            break;
    }
}

function handleOnPaymentFailed(response) {
    switch (response.resultCode) {
        case "Cancelled":
        case "Refused":
            window.location.href = "/result/failed";
            break;
        default:
            window.location.href = "/result/error";
            break;
    }
}

// Subscription tokenization flow
  async function startSubscription() {
      try {
          const paymentMethodsResponse = await fetch("/api/paymentMethods", {
              method: "POST",
              headers: { "Content-Type": "application/json" }
          }).then(response => response.json());

          const configuration = {
              paymentMethodsResponse: paymentMethodsResponse,
              clientKey,
              locale: "en_US",
              countryCode: 'NL',
              environment: "test",
              showPayButton: true,
              onSubmit: async (state, component, actions) => {
                  console.info("onSubmit (subscription)", state, component, actions);
                  try {
                      if (state.isValid) {
                          const { action, order, resultCode } = await fetch("/api/subscription-create", {
                              method: "POST",
                              body: state.data ? JSON.stringify(state.data) : "",
                              headers: { "Content-Type": "application/json" }
                          }).then(response => response.json());

                          if (!resultCode) {
                              actions.reject();
                              return;
                          }

                          actions.resolve({ resultCode, action, order });
                      }
                  } catch (error) {
                      console.error(error);
                      actions.reject();
                  }
              },
              onPaymentCompleted: (result, component) => {
                  console.info("onPaymentCompleted (subscription)", result, component);
                  handleOnPaymentCompleted(result, component);
              },
              onPaymentFailed: (result, component) => {
                  console.info("onPaymentFailed (subscription)", result, component);
                  handleOnPaymentFailed(result, component);
              },
              onError: (error, component) => {
                  console.error("onError", error.name, error.message, error.stack, component);
                  window.location.href = "/result/error";
              }
          };

          const paymentMethodsConfiguration = {
              card: {
                  showBrandIcon: true,
                  hasHolderName: true,
                  holderNameRequired: true,
                  name: "Credit or debit card",
                  amount: {
                      value: 0,
                      currency: "EUR",
                  }
              }
          };

          const adyenCheckout = await AdyenCheckout(configuration);
          const dropin = new Dropin(adyenCheckout, {
              paymentMethodsConfiguration: paymentMethodsConfiguration
          }).mount(document.getElementById("payment"));
      } catch (error) {
          console.error(error);
          alert("Error occurred. Look at console for details.");
      }
  }

  // Preauthorisation flow
  async function startPreauthorisation() {
      try {
          const paymentMethodsResponse = await fetch("/api/paymentMethods", {
              method: "POST",
              headers: { "Content-Type": "application/json" }
          }).then(response => response.json());

          const configuration = {
              paymentMethodsResponse: paymentMethodsResponse,
              clientKey,
              locale: "en_US",
              countryCode: 'NL',
              environment: "test",
              showPayButton: true,
              onSubmit: async (state, component, actions) => {
                  console.info("onSubmit (preauth)", state, component, actions);
                  try {
                      if (state.isValid) {
                          const { action, order, resultCode } = await fetch("/api/preauthorisation", {
                              method: "POST",
                              body: state.data ? JSON.stringify(state.data) : "",
                              headers: { "Content-Type": "application/json" }
                          }).then(response => response.json());

                          if (!resultCode) {
                              actions.reject();
                              return;
                          }

                          actions.resolve({ resultCode, action, order });
                      }
                  } catch (error) {
                      console.error(error);
                      actions.reject();
                  }
              },
              onPaymentCompleted: (result, component) => {
                  console.info("onPaymentCompleted (preauth)", result, component);
                  handleOnPaymentCompleted(result, component);
              },
              onPaymentFailed: (result, component) => {
                  console.info("onPaymentFailed (preauth)", result, component);
                  handleOnPaymentFailed(result, component);
              },
              onError: (error, component) => {
                  console.error("onError", error.name, error.message, error.stack, component);
                  window.location.href = "/result/error";
              }
          };

          const paymentMethodsConfiguration = {
              card: {
                  showBrandIcon: true,
                  hasHolderName: true,
                  holderNameRequired: true,
                  name: "Credit or debit card",
                  amount: {
                      value: 24999,
                      currency: "EUR",
                  }
              }
          };

          const adyenCheckout = await AdyenCheckout(configuration);
          const dropin = new Dropin(adyenCheckout, {
              paymentMethodsConfiguration: paymentMethodsConfiguration
          }).mount(document.getElementById("payment"));
      } catch (error) {
          console.error(error);
          alert("Error occurred. Look at console for details.");
      }
  }


const type = document.getElementById("type")?.innerHTML;
  if (type === "subscription") {
      startSubscription();
  } else if (type === "preauthorisation") {
      startPreauthorisation();
  }else {
      startCheckout();
  }
