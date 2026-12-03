package com.suizo.ps4.viewnode.util;

import io.grpc.ClientInterceptor;
import net.devh.boot.grpc.client.interceptor.GrpcGlobalClientInterceptor;
import org.springframework.context.annotation.Configuration;

@Configuration
public class GrpcClientConfig {

    @GrpcGlobalClientInterceptor
    public ClientInterceptor grpcDeadlineInterceptor() {
        return new GrpcDeadlineInterceptor(3);
    }

    @GrpcGlobalClientInterceptor
    public ClientInterceptor grpcJwtForwardingInterceptor() {
        return new GrpcJwtForwardingInterceptor();
    }

}