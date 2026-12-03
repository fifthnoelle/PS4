package com.suizo.ps4.viewnode.util;

import io.grpc.CallOptions;
import io.grpc.Channel;
import io.grpc.ClientCall;
import io.grpc.ClientInterceptor;
import io.grpc.MethodDescriptor;

import java.util.concurrent.TimeUnit;

public class GrpcDeadlineInterceptor implements ClientInterceptor {

    private final long timeoutSeconds;

    public GrpcDeadlineInterceptor(long timeoutSeconds) {
        this.timeoutSeconds = timeoutSeconds;
    }



    // if any node is frozen, view-node will abort (countdown)

    @Override
    public <ReqT, RespT> ClientCall<ReqT, RespT> interceptCall(
            MethodDescriptor<ReqT, RespT> method,
            CallOptions callOptions,
            Channel next) {
        if (callOptions.getDeadline() == null) {
            callOptions = callOptions.withDeadlineAfter(timeoutSeconds, TimeUnit.SECONDS);
        }
        return next.newCall(method, callOptions);
    }
}