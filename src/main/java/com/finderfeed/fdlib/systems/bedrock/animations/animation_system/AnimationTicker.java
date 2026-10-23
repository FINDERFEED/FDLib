package com.finderfeed.fdlib.systems.bedrock.animations.animation_system;

import com.finderfeed.fdlib.FDLib;
import com.finderfeed.fdlib.init.FDAnims;
import com.finderfeed.fdlib.systems.FDRegistries;
import com.finderfeed.fdlib.systems.bedrock.animations.Animation;
import com.finderfeed.fdlib.systems.bedrock.animations.AnimationContext;
import com.finderfeed.fdlib.systems.bedrock.animations.TransitionAnimation;
import com.finderfeed.fdlib.util.FDByteBufCodecs;
import com.finderfeed.fdlib.util.math.EasingType;
import com.finderfeed.fdlib.util.math.FDMathUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.Objects;
import java.util.function.Supplier;

public class AnimationTicker {


    public static final StreamCodec<FriendlyByteBuf,AnimationTicker> NO_NEXT_NETWORK_CODEC = FDByteBufCodecs.composite(
            ByteBufCodecs.FLOAT,ticker->ticker.elapsedTime,
            ByteBufCodecs.FLOAT,ticker->ticker.speedModifier,
            AnimationFader.FADER,ticker->ticker.animationFader,
            ByteBufCodecs.BOOL,ticker->ticker.reversed,
            ByteBufCodecs.STRING_UTF8,ticker->ticker.loopMode.name(),
            ByteBufCodecs.STRING_UTF8,ticker->ticker.animation.getName().toString(),
            ByteBufCodecs.BOOL,v->v.important,
            (elapsedTime,speedModifier,fader,reversed,loopModeName,animationName,important)->{
                ResourceLocation location = ResourceLocation.tryParse(animationName);
                Animation animation = FDRegistries.ANIMATIONS.get(location);
                if (animation == null){
                    FDLib.LOGGER.error("Unknown animation received from server: " + animationName);
                    animation = FDAnims.TEST.get();
                }
                Animation.LoopMode mode = Animation.LoopMode.valueOf(loopModeName);
                AnimationTicker ticker = new AnimationTicker(animation);
                ticker.loopMode = mode;
                ticker.reversed = reversed;
                ticker.elapsedTime = elapsedTime;
                ticker.speedModifier = speedModifier;
                ticker.animationFader = fader;
                ticker.important = important;
                return ticker;
            });

    public static final StreamCodec<FriendlyByteBuf, AnimationTicker> NETWORK_CODEC = new StreamCodec<FriendlyByteBuf, AnimationTicker>() {
        @Override
        public AnimationTicker decode(FriendlyByteBuf buf) {
            boolean hasNext = buf.readBoolean();
            AnimationTicker next = null;
            if (hasNext){
                next = NETWORK_CODEC.decode(buf);
            }
            AnimationTicker thisTicker = NO_NEXT_NETWORK_CODEC.decode(buf);
            thisTicker.next = next;
            return thisTicker;
        }

        @Override
        public void encode(FriendlyByteBuf buf, AnimationTicker ticker) {
            AnimationTicker next = ticker.next;
            buf.writeBoolean(next != null);
            if (next != null){
                NETWORK_CODEC.encode(buf,next);
            }
            NO_NEXT_NETWORK_CODEC.encode(buf, ticker);
        }
    };

    private AnimationTicker next = null;
    private float elapsedTime = 0;
    private float speedModifier = 1;
    private boolean reversed;
    private Animation.LoopMode loopMode;
    private Animation animation;
    private boolean important = false;
    private AnimationFader animationFader = new AnimationFader(EasingType.LINEAR, EasingType.LINEAR, 20, 20);

    public AnimationTicker(AnimationTicker other){
        this.elapsedTime = other.getElapsedTime();
        this.speedModifier = other.speedModifier;
        this.loopMode = other.loopMode;
        this.animation = other.getAnimation();
        this.reversed = other.reversed;
        this.next = other.next;
        this.important = other.important;
        this.animationFader = new AnimationFader(other.getAnimationFader());
    }

    public AnimationTicker(Animation animation){
        this.animation = animation;
        this.loopMode = animation.getDefaultLoopMode();
    }

    public void tick(){
        this.animationFader.tick();
        var loopMode = this.getLoopMode();
        if (loopMode != Animation.LoopMode.LOOP) {
            elapsedTime = Mth.clamp(elapsedTime + speedModifier, 0, animation.getAnimTime());
            if (loopMode == Animation.LoopMode.ONCE && this.timeEnded() && !this.animationFader.isFadingOut()){
                this.animationFader.fadedOut();
            }
        }else{
            elapsedTime = (elapsedTime + speedModifier);
            elapsedTime = elapsedTime % this.animation.getAnimTime();
        }
    }

    public AnimationFader getAnimationFader() {
        return animationFader;
    }

    public boolean fadedOut(){
        return this.animationFader.fadedOut();
    }

    public void resetTime(){
        elapsedTime = 0;
    }

    public void addVariables(AnimationContext context,float partialTicks){
        context.variables.put("query.anim_time",(elapsedTime + partialTicks * this.speedModifier) / 20f);
        context.variables.put("math.pi",(float) Math.PI);
    }

    public boolean hasEnded(){
        return this.fadedOut();
    }

    public boolean timeEnded(){
        if (this.getLoopMode() == Animation.LoopMode.LOOP){
            return false;
        }
        return this.elapsedTime == this.animation.getAnimTime();
    }

    public boolean isImportant() {
        return important;
    }

    public AnimationTicker getNext() {
        return next;
    }

    public boolean isReversed() {
        return reversed;
    }

    public Animation getAnimation() {
        return animation;
    }

    public float getElapsedTime() {
        return elapsedTime;
    }

    public float getTime(float partialTicks){

        partialTicks *= this.getSpeedModifier();

        if (loopMode != Animation.LoopMode.LOOP) {
            if (reversed) {
                return Mth.clamp(this.animation.getAnimTime() - this.getElapsedTime() - partialTicks, 0, this.animation.getAnimTime());
            } else {
                return Mth.clamp(this.getElapsedTime() + partialTicks, 0, this.animation.getAnimTime());
            }
        }else{
            if (reversed) {

                float time = this.animation.getAnimTime() - this.getElapsedTime() - partialTicks;

                if (time < 0){
                    return this.animation.getAnimTime() + time;
                }else{
                    return time;
                }

            } else {
                return (this.getElapsedTime() + partialTicks) % this.animation.getAnimTime();
            }
        }
    }

    public float getSpeedModifier() {
        return speedModifier;
    }

    public Animation.LoopMode getLoopMode() {
        return loopMode;
    }

    public void setAnimation(Animation animation) {
        this.animation = animation;
    }

    public void setSpeedModifier(float speedModifier) {
        this.speedModifier = speedModifier;
    }

    public void setLoopMode(Animation.LoopMode loopMode) {
        this.loopMode = loopMode;
    }

    public void setTransitionTime(int transitionTime) {
        this.animationFader.setInFadeTime(transitionTime);
        this.animationFader.setOutFadeTime(transitionTime);
    }

    public static Builder builder(Animation animation){
        return new Builder(animation);
    }
    public static Builder builder(Supplier<Animation> animation){
        return new Builder(animation.get());
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        AnimationTicker that = (AnimationTicker) o;
        return this.animation.equals(that.animation)
                && this.animationFader.equals(that.animationFader)
                && this.loopMode == that.loopMode
                && Float.compare(this.speedModifier, that.speedModifier) == 0
                && (this.reversed == that.reversed)
                && Objects.equals(next,that.next);
    }

    @Override
    public int hashCode() {
        return Objects.hash(elapsedTime, speedModifier, this.animationFader, loopMode, animation);
    }

    public static class Builder {

        private AnimationTicker ticker;

        public Builder(Animation animation){
            this.ticker = new AnimationTicker(animation);
        }


        public Builder important(){
            this.ticker.important = true;
            return this;
        }

        public Builder nextAnimation(AnimationTicker ticker){
            this.ticker.next = ticker;
            return this;
        }

        public Builder setLoopMode(Animation.LoopMode mode){
            this.ticker.loopMode = mode;
            return this;
        }

        public Builder setTransitionTime(int time){
            this.ticker.animationFader.setInFadeTime(time);
            this.ticker.animationFader.setOutFadeTime(time);
            return this;
        }

        public Builder setInFadeTime(int time){
            this.ticker.animationFader.setInFadeTime(time);
            return this;
        }

        public Builder setOutFadeTime(int time){
            this.ticker.animationFader.setOutFadeTime(time);
            return this;
        }

        public Builder setOutEasingType(EasingType easingType){
            this.ticker.animationFader.setOutEasingType(easingType);
            return this;
        }

        public Builder setInEasingType(EasingType easingType){
            this.ticker.animationFader.setInEasingType(easingType);
            return this;
        }

        public Builder setSpeed(float modifier){
            this.ticker.speedModifier = modifier;
            return this;
        }

        public Builder startTime(float startTime){
            this.ticker.elapsedTime = Mth.clamp(startTime,0,ticker.animation.getAnimTime());
            return this;
        }

        public Builder reversed(){
            ticker.reversed = true;
            return this;
        }

        public AnimationTicker build(){
            return ticker;
        }

    }
}
