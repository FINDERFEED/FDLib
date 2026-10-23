package com.finderfeed.fdlib.systems.bedrock.animations.animation_system;

import com.finderfeed.fdlib.util.FDByteBufCodecs;
import com.finderfeed.fdlib.util.math.EasingType;
import com.finderfeed.fdlib.util.math.FDMathUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;

import java.util.Objects;

public class AnimationFader {

    private static final int MAX = 100;

    public static final StreamCodec<FriendlyByteBuf, AnimationFader> FADER = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, ticker -> ticker.inEasingType.name(),
            ByteBufCodecs.STRING_UTF8, ticker -> ticker.outEasingType.name(),
            ByteBufCodecs.INT, ticker -> ticker.inFadeTime,
            ByteBufCodecs.INT, ticker -> ticker.outFadeTime,
            (inEasingType, outEasingType, inFadeTime, outFadeTime) -> {
                return new AnimationFader(
                        EasingType.valueOf(inEasingType),
                        EasingType.valueOf(outEasingType),
                        inFadeTime,
                        outFadeTime
                );
            }
    );

    private EasingType inEasingType;
    private EasingType outEasingType;
    private int inFadeTime;
    private int outFadeTime;

    private float fadingTicker = 0;
    private float fadingTickerO = 0;
    private boolean fadingIn;
    private boolean fadingOut;

    public AnimationFader(AnimationFader other){
        this.inEasingType = other.getInEasingType();
        this.outEasingType = other.getOutEasingType();
        this.inFadeTime = other.getInFadeTime();
        this.outFadeTime = other.getOutFadeTime();
    }

    public AnimationFader(EasingType inEasingType, EasingType outEasingType, int inFadeTime, int outFadeTime) {
        this.inEasingType = inEasingType;
        this.outEasingType = outEasingType;
        this.inFadeTime = inFadeTime;
        this.outFadeTime = outFadeTime;
    }

    public void tick(){
        fadingTickerO = fadingTicker;
        if (this.isFadingIn()){
            float linearStep = MAX / (float) inFadeTime;
            float linear = this.inEasingType.inverseFunctionApply(fadingTicker / MAX) * MAX + linearStep;
            float newValue = this.inEasingType.apply(linear / MAX) * MAX;
            this.fadingTicker = Mth.clamp(newValue, 0, MAX);
        }else if (this.isFadingOut()){
            float linearStep = MAX / (float) outFadeTime;
            float linear = this.outEasingType.inverseFunctionApply(fadingTicker / MAX) * MAX - linearStep;
            float newValue = this.outEasingType.apply(linear / MAX) * MAX;
            this.fadingTicker = Mth.clamp(newValue, 0, MAX);
        }
    }

    public void setMaxFadeCoefficient(){
        this.fadingTicker = MAX;
        this.fadingTickerO = MAX;
    }

    public boolean fadedOut(){
        return this.fadingOut && Float.compare(fadingTicker, 0) == 0;
    }

    public float getFadePercent(float pticks){
        return FDMathUtil.lerp(fadingTickerO, fadingTicker, pticks) / MAX;
    }

    public void setInFadeTime(int inFadeTime) {
        this.inFadeTime = inFadeTime;
    }

    public void setOutFadeTime(int outFadeTime) {
        this.outFadeTime = outFadeTime;
    }

    public void setInEasingType(EasingType inEasingType) {
        this.inEasingType = inEasingType;
    }

    public void setOutEasingType(EasingType outEasingType) {
        this.outEasingType = outEasingType;
    }

    public void fadeIn(){
        this.fadingIn = true;
        this.fadingOut = false;
    }

    public void fadeOut(){
        this.fadingOut = true;
        this.fadingIn = false;
    }

    public boolean isFadingIn() {
        return fadingIn;
    }

    public boolean isFadingOut() {
        return fadingOut;
    }

    public EasingType getInEasingType() {
        return inEasingType;
    }

    public EasingType getOutEasingType() {
        return outEasingType;
    }

    public int getInFadeTime() {
        return inFadeTime;
    }

    public int getOutFadeTime() {
        return outFadeTime;
    }

    @Override
    public boolean equals(Object object) {
        if (object == null || getClass() != object.getClass()) return false;
        AnimationFader that = (AnimationFader) object;
        return inFadeTime == that.inFadeTime && outFadeTime == that.outFadeTime && inEasingType == that.inEasingType && outEasingType == that.outEasingType;
    }

    @Override
    public int hashCode() {
        return Objects.hash(inEasingType, outEasingType, inFadeTime, outFadeTime);
    }
}
