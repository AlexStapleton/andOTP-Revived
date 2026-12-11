/*
 * Copyright (C) 2026 andOTP-Revived contributors
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

package org.shadowice.flocke.andotp.Intro;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.SystemBarStyle;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import org.shadowice.flocke.andotp.R;

import java.util.ArrayList;
import java.util.List;

/**
 * Minimal replacement for the IntroActivity of the "material-intro" library
 * (com.heinrichreimersoftware:material-intro), which was only ever published on the
 * now-defunct jcenter repository and predates edge-to-edge and predictive back.
 *
 * Only the API surface andOTP actually uses is provided. Differences to the library:
 *  - navigation is button-only (no swiping),
 *  - the system back gesture moves to the previous slide and never leaves the intro,
 *  - the activity does not restore its slides after being recreated; the intro starts over.
 */
public abstract class IntroActivity extends AppCompatActivity {

    public interface OnNavigationBlockedListener {
        int DIRECTION_FORWARD = 1;
        int DIRECTION_BACKWARD = -1;

        void onNavigationBlocked(int position, int direction);
    }

    public interface OnSlideSelectedListener {
        void onSlideSelected(int position);
    }

    private static final String FRAGMENT_TAG_PREFIX = "intro_slide_";

    private final List<SlideFragment> slides = new ArrayList<>();
    private final List<OnNavigationBlockedListener> navigationBlockedListeners = new ArrayList<>();
    private final List<OnSlideSelectedListener> slideSelectedListeners = new ArrayList<>();

    private int currentPosition = 0;
    private boolean slidesAttached = false;

    private ImageButton buttonBack;
    private ImageButton buttonNext;
    private LinearLayout indicator;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        // The slides of the intro hold references to each other and are created with constructor
        // arguments, so they cannot be re-instantiated by the FragmentManager. Configuration changes
        // are handled by the activity itself (see AndroidManifest.xml); if the activity is still
        // recreated (e.g. after process death) the intro simply starts over.
        super.onCreate(null);

        // Light system bar icons on the dark green background
        EdgeToEdge.enable(this, SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT));
        setContentView(R.layout.activity_intro);

        View root = findViewById(R.id.introRoot);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout()
                    | WindowInsetsCompat.Type.ime());
            v.setPadding(insets.left, insets.top, insets.right, insets.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        buttonBack = findViewById(R.id.introButtonBack);
        buttonNext = findViewById(R.id.introButtonNext);
        indicator = findViewById(R.id.introIndicator);

        buttonBack.setOnClickListener(v -> previousSlide());
        buttonNext.setOnClickListener(v -> nextSlide());

        // Predictive back (Android 16+ for apps targeting API 36+) no longer calls onBackPressed().
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                // Never leave the intro: the app would end up in an uninitialized state.
                previousSlide();
            }
        });
    }

    @Override
    protected void onPostCreate(@Nullable Bundle savedInstanceState) {
        super.onPostCreate(savedInstanceState);
        attachSlides();
    }

    private void attachSlides() {
        if (slidesAttached)
            return;
        slidesAttached = true;

        FragmentManager fm = getSupportFragmentManager();
        FragmentTransaction transaction = fm.beginTransaction();
        for (int i = 0; i < slides.size(); i++) {
            SlideFragment slide = slides.get(i);
            transaction.add(R.id.introSlideContainer, slide, FRAGMENT_TAG_PREFIX + i);
            if (i != currentPosition)
                transaction.hide(slide);
        }
        transaction.commitNow();

        buildIndicator();
        updateNavigation();

        for (OnSlideSelectedListener listener : slideSelectedListeners)
            listener.onSlideSelected(currentPosition);
    }

    // ---- API used by the subclasses (mirrors the subset of material-intro used by andOTP) ----

    public void addSlide(@NonNull SlideFragment slide) {
        if (slidesAttached)
            throw new IllegalStateException("Slides must be added in onCreate()");
        slides.add(slide);
    }

    public List<SlideFragment> getSlides() {
        return slides;
    }

    public int getCount() {
        return slides.size();
    }

    public int getCurrentSlidePosition() {
        return currentPosition;
    }

    public void addOnNavigationBlockedListener(OnNavigationBlockedListener listener) {
        navigationBlockedListeners.add(listener);
    }

    public void addOnSlideSelectedListener(OnSlideSelectedListener listener) {
        slideSelectedListeners.add(listener);
    }

    /**
     * Data returned to the calling activity when the intro is finished.
     */
    public Intent onSendActivityResult(int result) {
        return null;
    }

    public void nextSlide() {
        if (slides.isEmpty())
            return;

        if (!slides.get(currentPosition).canGoForward()) {
            for (OnNavigationBlockedListener listener : navigationBlockedListeners)
                listener.onNavigationBlocked(currentPosition, OnNavigationBlockedListener.DIRECTION_FORWARD);
            return;
        }

        if (currentPosition >= slides.size() - 1) {
            setResult(RESULT_OK, onSendActivityResult(RESULT_OK));
            finish();
        } else {
            goToSlide(currentPosition + 1);
        }
    }

    public void previousSlide() {
        if (currentPosition == 0)
            return;

        if (!slides.get(currentPosition).canGoBackward()) {
            for (OnNavigationBlockedListener listener : navigationBlockedListeners)
                listener.onNavigationBlocked(currentPosition, OnNavigationBlockedListener.DIRECTION_BACKWARD);
            return;
        }

        goToSlide(currentPosition - 1);
    }

    private void goToSlide(int position) {
        if (position == currentPosition || position < 0 || position >= slides.size())
            return;

        // Slides are hidden, not destroyed, so a focused field (e.g. the password) would keep its
        // focus and the keyboard would stay open over the next slide.
        View focused = getCurrentFocus();
        if (focused != null) {
            focused.clearFocus();
            WindowCompat.getInsetsController(getWindow(), focused).hide(WindowInsetsCompat.Type.ime());
        }

        getSupportFragmentManager().beginTransaction()
                .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
                .hide(slides.get(currentPosition))
                .show(slides.get(position))
                .commitNow();

        currentPosition = position;
        updateNavigation();

        for (OnSlideSelectedListener listener : slideSelectedListeners)
            listener.onSlideSelected(position);
    }

    /**
     * Refresh the navigation buttons, e.g. after the state of the current slide changed.
     */
    public void updateNavigation() {
        if (buttonBack == null || slides.isEmpty())
            return;

        SlideFragment current = slides.get(currentPosition);

        boolean showBack = currentPosition > 0 && current.canGoBackward();
        buttonBack.setVisibility(showBack ? View.VISIBLE : View.INVISIBLE);

        boolean last = currentPosition == slides.size() - 1;
        buttonNext.setImageResource(last ? R.drawable.ic_intro_done : R.drawable.ic_intro_next);
        buttonNext.setContentDescription(getString(last ? R.string.intro_button_finish : R.string.intro_button_next));

        for (int i = 0; i < indicator.getChildCount(); i++)
            indicator.getChildAt(i).setAlpha(i == currentPosition ? 1.0f : 0.4f);
    }

    private void buildIndicator() {
        indicator.removeAllViews();
        int size = getResources().getDimensionPixelSize(R.dimen.intro_indicator_size);
        int margin = size / 2;
        for (int i = 0; i < slides.size(); i++) {
            View dot = new View(this);
            dot.setBackgroundResource(R.drawable.intro_indicator_dot);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMargins(margin, 0, margin, 0);
            indicator.addView(dot, lp);
        }
    }
}
