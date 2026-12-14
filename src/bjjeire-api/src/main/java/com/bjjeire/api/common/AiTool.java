package com.bjjeire.api.common;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Marks one operation as an assistant tool. The OpenAPI customizer copies it to {@code x-ai-tool}. */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface AiTool {
    /** {@code read} or {@code write}. */
    String kind();

    /** Whether a person confirms the write before it runs. */
    boolean confirm() default false;

    /** One line an assistant can show. */
    String summary();
}
