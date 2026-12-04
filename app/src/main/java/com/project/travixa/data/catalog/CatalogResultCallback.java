package com.project.travixa.data.catalog;

import com.project.travixa.network.ApiFailure;

public interface CatalogResultCallback<T> {
    void onSuccess(T data, CatalogDataSource source);
    void onFailure(ApiFailure failure);
}
