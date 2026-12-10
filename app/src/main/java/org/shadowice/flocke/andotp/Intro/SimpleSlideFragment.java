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

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import org.shadowice.flocke.andotp.R;

/**
 * A slide that only shows a title and a description (replacement for material-intro's SimpleSlide).
 */
public class SimpleSlideFragment extends SlideFragment {
    private static final String ARG_TITLE = "title";
    private static final String ARG_DESCRIPTION = "description";
    private static final String ARG_CAN_GO_BACKWARD = "can_go_backward";

    public SimpleSlideFragment() {
    }

    public static SimpleSlideFragment newInstance(@StringRes int title, @StringRes int description, boolean canGoBackward) {
        SimpleSlideFragment fragment = new SimpleSlideFragment();
        Bundle args = new Bundle();
        args.putInt(ARG_TITLE, title);
        args.putInt(ARG_DESCRIPTION, description);
        args.putBoolean(ARG_CAN_GO_BACKWARD, canGoBackward);
        fragment.setArguments(args);
        return fragment;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.component_intro_simple, container, false);

        Bundle args = requireArguments();
        ((TextView) root.findViewById(R.id.introSimpleTitle)).setText(args.getInt(ARG_TITLE));
        ((TextView) root.findViewById(R.id.introSimpleDescription)).setText(args.getInt(ARG_DESCRIPTION));

        return root;
    }

    @Override
    public boolean canGoBackward() {
        return getArguments() == null || getArguments().getBoolean(ARG_CAN_GO_BACKWARD, true);
    }
}
