package com.finderfeed.fdlib.util.math;

import com.finderfeed.fdlib.util.rendering.FDEasings;

import java.util.function.Function;

public enum EasingType {

    LINEAR(i->i, i -> i),
    EASE_IN(FDEasings::easeIn, FDEasings::easeInInverse),
    EASE_OUT(FDEasings::easeOut, FDEasings::easeOutInverse),
    EASE_IN_OUT(FDEasings::easeInOut, FDEasings::easeInOutInverse)
    ;

    Function<Float,Float> func;
    Function<Float,Float> inverseFunc;

    EasingType(Function<Float,Float> func, Function<Float, Float> inverseFunc){
        this.func = func;
        this.inverseFunc = inverseFunc;
    }

    public float apply(float p){
        return func.apply(p);
    }

    public float inverseFunctionApply(float p){
        return inverseFunc.apply(p);
    }

}
