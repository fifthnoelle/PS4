package com.suizo.ps4.viewnode.util;

import com.suizo.ps4.viewnode.CurrentUser;
import io.grpc.*;
import jakarta.servlet.http.HttpSession;
import net.devh.boot.grpc.client.interceptor.GrpcGlobalClientInterceptor;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;



public class GrpcJwtForwardingInterceptor implements ClientInterceptor {

    private static final Metadata.Key<String> AUTHORIZATION_KEY =
            Metadata.Key.of("Authorization", Metadata.ASCII_STRING_MARSHALLER);

    @Override
    public <ReqT, RespT> ClientCall<ReqT, RespT> interceptCall(
            MethodDescriptor<ReqT, RespT> method,
            CallOptions callOptions,
            Channel next) {

        return new ForwardingClientCall.SimpleForwardingClientCall<>(next.newCall(method, callOptions)) {
            @Override
            public void start(Listener<RespT> responseListener, Metadata headers) {
                var attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
                if (attrs != null) {
                    HttpSession session = attrs.getRequest().getSession(false);
                    if (session != null) {
                        Object token = session.getAttribute(CurrentUser.SESSION_TOKEN_KEY);
                        if (token instanceof String jwt && !jwt.isBlank()) {
                            headers.put(AUTHORIZATION_KEY, "Bearer " + jwt);
                        }
                    }
                }
                super.start(responseListener, headers);
            }
        };
    }
}