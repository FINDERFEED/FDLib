package com.finderfeed.fdlib.systems.bedrock.animations.animation_system;

import com.finderfeed.fdlib.data_structures.Pair;
import com.finderfeed.fdlib.systems.bedrock.animations.Animation;
import com.finderfeed.fdlib.systems.bedrock.animations.AnimationContext;
import com.finderfeed.fdlib.systems.bedrock.models.FDModel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.function.BiConsumer;

public abstract class AnimationSystem {

    private HashMap<String, LinkedList<AnimationTicker>> tickers = new HashMap<>();

    private HashMap<String, Float> variables = new HashMap<>();

    private boolean isFrozen;

    private BiConsumer<FDModel, Float> animationsApplyListener;

    public void tick(){
        if (this.isFrozen()) return;
        var entryIterator = tickers.entrySet().iterator();

        List<Pair<String, AnimationTicker>> nextAnimations = new ArrayList<>();

        while (entryIterator.hasNext()){
            var entry = entryIterator.next();
            LinkedList<AnimationTicker> tickers = entry.getValue();

            var tickerIterator = tickers.iterator();
            // Now adding comments to code feels like your code is AI gen bruh
            while (tickerIterator.hasNext()){
                AnimationTicker ticker = tickerIterator.next();
                AnimationFader fader = ticker.getAnimationFader();
                // Animation faded out - remove it
                ticker.tick();

                if (fader.fadedOut()){
                    tickerIterator.remove();
                } else if (!fader.isFadingOut() && ticker.timeEnded()){
                    // Time ended - start next animation
                    var nextAnim = ticker.getNext();
                    if (nextAnim != null){
                        nextAnimations.add(new Pair<>(entry.getKey(), nextAnim));
                    }
                    // Time ended - if loop mode is once and if fade out time equals 0 yeet it out, else start fading out
                    Animation.LoopMode mode = ticker.getLoopMode();
                    if (mode == Animation.LoopMode.ONCE){
                        if (fader.getOutFadeTime() == 0){
                            tickerIterator.remove();
                        }else{
                            fader.fadeOut();
                        }
                    }
                }
            }
        }

        for (var pair : nextAnimations){
            this.startAnimation(pair.first, pair.second);
        }

    }

    public void applyAnimations(FDModel model,float partialTicks){
        model.resetTransformations();
        if (animationsApplyListener != null){
            animationsApplyListener.accept(model, partialTicks);
        }
        for (var entry : tickers.values()){
            for (var ticker : entry){
                Animation animation = ticker.getAnimation();
                AnimationContext context = new AnimationContext(animation, ticker.getLoopMode());
                context.variables = variables;
                ticker.addVariables(context,partialTicks);
                animation.applyAnimation(context, model, ticker.getTime(partialTicks), ticker.getAnimationFader().getFadePercent(partialTicks));
            }
        }
    }

    public void setAnimationsApplyListener(BiConsumer<FDModel, Float> animationsApplyListener) {
        this.animationsApplyListener = animationsApplyListener;
    }

    public void setFrozen(boolean frozen) {
        isFrozen = frozen;
        this.onFreeze(frozen);
    }

    public boolean isFrozen() {
        return isFrozen;
    }

    public void startAnimation(String name, AnimationTicker ticker){
        AnimationTicker current = this.getTicker(name);
        var list = this.tickers.computeIfAbsent(name, i -> new LinkedList<>());
        if (current == null){
            ticker.getAnimationFader().setMaxFadeCoefficient();
            list.add(ticker);
        }else{
            var currentFader = current.getAnimationFader();
            if (!currentFader.isFadingOut() && ticker.equals(current) && !ticker.isImportant()) return;
            if (!currentFader.isFadingOut()){
                if (currentFader.getOutFadeTime() == 0){
                    list.removeLast();
                }else{
                    currentFader.fadeOut();
                }
            }
            var tickerFader = ticker.getAnimationFader();
            if (tickerFader.getInFadeTime() != 0){
                ticker.getAnimationFader().fadeIn();
            }else{
                tickerFader.setMaxFadeCoefficient();
            }
            list.add(ticker);
        }
        this.onAnimationStart(name,ticker);
    }

    public void stopAnimation(String name){
        AnimationTicker ticker = this.getTicker(name);
        if (ticker != null){
            AnimationFader fader = ticker.getAnimationFader();
            if (!fader.isFadingOut()){
                if (fader.getOutFadeTime() == 0){
                    var list = this.tickers.computeIfAbsent(name, i -> new LinkedList<>());
                    list.removeLast();
                }else{
                    fader.fadeOut();
                }
            }
        }
        this.onAnimationStop(name);
    }

    public void setVariable(String name,float variable){
        this.variables.put(name,variable);
        this.onVariableAdded(name,variable);
    }

    public float getVariable(String name){
        return this.variables.get(name);
    }

    public AnimationTicker getTicker(String name){
        if (!tickers.containsKey(name)){
            return null;
        }
        var list = tickers.get(name);
        if (list.isEmpty()){
            return null;
        }
        return list.getLast();
    }

    public Animation getTickerAnimation(String ticker){
        var animTicker = this.getTicker(ticker);
        if (animTicker != null){
            return animTicker.getAnimation();
        }else{
            return null;
        }
    }

    public HashMap<String, AnimationTicker> getTickers() {
        HashMap<String, AnimationTicker> lastAnimationTickers = new HashMap<>();
        for (var entry : this.tickers.entrySet()){
            var name = entry.getKey();
            var ticker = this.getTicker(name);
            if (ticker != null){
                if (!ticker.getAnimationFader().isFadingOut()){
                    lastAnimationTickers.put(name, ticker);
                }
            }
        }
        return lastAnimationTickers;
    }

    public void syncPacket(List<TickerSyncInstance> syncInstances){
        this.tickers.clear();
        for (var syncInstance : syncInstances){
            String name = syncInstance.tickerName();
            AnimationTicker ticker = syncInstance.ticker();
            ticker.getAnimationFader().setMaxFadeCoefficient();
            this.tickers.computeIfAbsent(name, i -> new LinkedList<>()).add(ticker);
        }
    }


    public abstract void onAnimationStart(String name, AnimationTicker ticker);
    public abstract void onAnimationStop(String name);
    public abstract void onFreeze(boolean state);
    public abstract void onVariableAdded(String name,float variable);

}
