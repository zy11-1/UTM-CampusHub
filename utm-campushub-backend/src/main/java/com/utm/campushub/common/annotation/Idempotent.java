package com.utm.campushub.common.annotation;

import java.lang.annotation.*;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Idempotent {
    String prefix() default "campushub:idem:";
    long expireSeconds() default 15;
}
