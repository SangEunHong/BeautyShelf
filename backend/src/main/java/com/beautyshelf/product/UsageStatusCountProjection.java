package com.beautyshelf.product;

public interface UsageStatusCountProjection {

    UsageStatus getStatus();

    long getCount();
}
