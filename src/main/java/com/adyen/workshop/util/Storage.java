package com.adyen.workshop.util;                                                                                                                                                                                      

  import java.util.HashSet;
  import java.util.Set;

  public class Storage {

      public record Token(String recurringReference, String paymentMethod, String shopperReference) {
      }

      private static Set<Token> tokens = new HashSet<>();

      public static Set<Token> getAllTokens() {
          return tokens;
      }

      public static void add(String token, String paymentMethod, String shopperReference) {
          tokens.add(new Token(token, paymentMethod, shopperReference));
      }

      public static void remove(String token, String shopperReference) {
          tokens.removeIf(x -> x.recurringReference.equals(token) && x.shopperReference.equals(shopperReference));
      }
  }