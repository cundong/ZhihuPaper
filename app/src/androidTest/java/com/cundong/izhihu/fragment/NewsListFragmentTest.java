package com.cundong.izhihu.fragment;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.SystemClock;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;

import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.cundong.izhihu.R;
import com.cundong.izhihu.adapter.NewsAdapter;
import com.cundong.izhihu.entity.NewsListEntity.NewsEntity;

import java.util.Collections;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class NewsListFragmentTest {

    @Test
    public void downwardDragTriggersRefreshInterceptionOnlyAtTop() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context context = new ContextThemeWrapper(ApplicationProvider.getApplicationContext(),
                    R.style.Theme_Daily_AppTheme_Light);
            SwipeRefreshLayout refresh = (SwipeRefreshLayout) new NewsListFragment()
                    .onCreateView(LayoutInflater.from(context), null, null);
            ListView list = refresh.findViewById(R.id.list);
            ArrayAdapter<String> rows = new ArrayAdapter<>(context, android.R.layout.simple_list_item_1);
            for (int index = 0; index < 30; index++) {
                rows.add("Story " + index);
            }
            list.setAdapter(rows);
            layout(refresh);

            assertTrue("A drag at the top should be intercepted for refresh",
                    interceptsDownwardDrag(refresh));

            list.setSelectionFromTop(0, -list.getChildAt(0).getHeight() / 2);
            layout(refresh);
            assertTrue("A partially visible first row still allows scrolling back",
                    list.canScrollList(-1));
            assertFalse("Keep dragging the list while its first row is partly offscreen",
                    interceptsDownwardDrag(refresh));

            list.setSelectionFromTop(5, 0);
            layout(refresh);
            assertTrue("The list is scrolled beyond the first row", list.canScrollList(-1));
            assertFalse("Keep dragging the list when scrolled away from the top",
                    interceptsDownwardDrag(refresh));
        });
    }

    @Test
    public void appendingAPageKeepsVisibleTitleAndUpdatesReadStateOnTheSameStory() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context context = new ContextThemeWrapper(ApplicationProvider.getApplicationContext(),
                    R.style.Theme_Daily_AppTheme_Light);
            ListView list = new ListView(context);
            NewsEntity first = new NewsEntity();
            first.title = "First article";
            first.hint = "Author";
            NewsEntity second = new NewsEntity();
            second.title = "Next article";
            NewsAdapter adapter = new NewsAdapter(context, Collections.singletonList(first), new NewsListFragment());
            View row = adapter.getView(0, null, list);
            TextView title = row.findViewById(R.id.list_item_title);
            int unreadColor = title.getCurrentTextColor();
            AtomicInteger titleBinds = new AtomicInteger();
            title.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
                public void onTextChanged(CharSequence s, int start, int before, int count) { titleBinds.incrementAndGet(); }
                public void afterTextChanged(Editable s) { }
            });
            adapter.appendData(Collections.singletonList(second));
            adapter.getView(0, row, list);
            first.is_read = true;
            adapter.getView(0, row, list);
            assertNotEquals(unreadColor, title.getCurrentTextColor());
            assertEquals(0, titleBinds.get());

            adapter.getView(1, row, list);
            assertEquals("Next article", title.getText().toString());
            assertEquals(unreadColor, title.getCurrentTextColor());
            assertEquals(View.GONE, row.findViewById(R.id.feed_hint).getVisibility());
        });
    }

    private static void layout(View view) {
        int parentSize = View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY);
        view.measure(parentSize, parentSize);
        view.layout(0, 0, 600, 600);
    }

    private static boolean interceptsDownwardDrag(SwipeRefreshLayout refresh) {
        long start = SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(start, start, MotionEvent.ACTION_DOWN, 300, 100, 0);
        MotionEvent move = MotionEvent.obtain(start, start + 120, MotionEvent.ACTION_MOVE, 300, 400, 0);
        MotionEvent cancel = MotionEvent.obtain(start, start + 120, MotionEvent.ACTION_CANCEL, 300, 400, 0);
        try {
            refresh.onInterceptTouchEvent(down);
            return refresh.onInterceptTouchEvent(move);
        } finally {
            refresh.onInterceptTouchEvent(cancel);
            down.recycle();
            move.recycle();
            cancel.recycle();
        }
    }
}
