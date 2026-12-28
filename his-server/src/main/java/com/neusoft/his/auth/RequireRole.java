package com.neusoft.his.auth;

import com.neusoft.his.common.enums.RoleCode;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 员工接口所需角色（在拦截器中于业务方法执行前校验，拒绝不产生副作用）。 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireRole {
    RoleCode[] value();
}
