package com.project.travixa.network;

public interface ResultCallback<T> {

    void onSuccess(T data);

    void onFailure(ApiFailure failure);
}
