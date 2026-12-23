package com.nimbleways.springboilerplate.enums;

public enum ProductType {
    NORMAL, SEASONAL, EXPIRABLE, UNKNOWN;

    public static ProductType fromString(String type) {
        for (ProductType productType : values()) {
            if (type.equals(productType.name())) {
                return productType;
            }
        }
        return UNKNOWN;
    }
}