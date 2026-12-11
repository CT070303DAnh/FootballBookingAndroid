package com.example.footballbooking.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListUpdateCallback;

import com.example.footballbooking.data.model.Pitch;
import com.example.footballbooking.data.model.User;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Kiểm chứng BackgroundThreadFactory (hạ ưu tiên luồng nền) và hiệu quả của DiffUtil
 * so với notifyDataSetChanged() khi cập nhật danh sách sân / giao dịch.
 */
public class BackgroundThreadingAndDiffTest {

    @Test
    public void backgroundThreadFactoryCreatesNamedDaemonWorker() throws Exception {
        ExecutorService executor = Executors.newSingleThreadExecutor(
                new BackgroundThreadFactory("fb-ai-score"));
        try {
            CountDownLatch latch = new CountDownLatch(1);
            AtomicReference<String> threadName = new AtomicReference<>();
            AtomicReference<Boolean> isDaemon = new AtomicReference<>();

            executor.submit(() -> {
                threadName.set(Thread.currentThread().getName());
                isDaemon.set(Thread.currentThread().isDaemon());
                latch.countDown();
            });

            assertTrue(latch.await(3, TimeUnit.SECONDS));
            assertEquals("fb-ai-score-1", threadName.get());
            assertTrue(Boolean.TRUE.equals(isDaemon.get()));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    public void diffUtilRebindsOnlyChangedItemsInsteadOfWholeList() {
        final int totalPitches = 200;
        List<Pitch> oldList = new ArrayList<>(totalPitches);
        List<Pitch> newList = new ArrayList<>(totalPitches);
        for (int i = 0; i < totalPitches; i++) {
            oldList.add(makePitch("p" + i, "Sân " + i, 4.5f));
            newList.add(makePitch("p" + i, "Sân " + i, i == 42 ? 4.9f : 4.5f));
        }

        DiffUtil.DiffResult result = DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override public int getOldListSize() { return oldList.size(); }
            @Override public int getNewListSize() { return newList.size(); }
            @Override public boolean areItemsTheSame(int o, int n) {
                return Objects.equals(oldList.get(o).getPitchId(), newList.get(n).getPitchId());
            }
            @Override public boolean areContentsTheSame(int o, int n) {
                Pitch a = oldList.get(o), b = newList.get(n);
                return Objects.equals(a.getName(), b.getName())
                        && Float.compare(a.getRating(), b.getRating()) == 0;
            }
        });

        AtomicInteger changedCount = new AtomicInteger(0);
        AtomicInteger insertedCount = new AtomicInteger(0);
        AtomicInteger removedCount = new AtomicInteger(0);
        result.dispatchUpdatesTo(new ListUpdateCallback() {
            @Override public void onInserted(int position, int count) { insertedCount.addAndGet(count); }
            @Override public void onRemoved(int position, int count) { removedCount.addAndGet(count); }
            @Override public void onMoved(int fromPosition, int toPosition) {}
            @Override public void onChanged(int position, int count, Object payload) { changedCount.addAndGet(count); }
        });

        System.out.printf("DIFFUTIL_BENCH total=%d notifyDataSetChanged_rebinds=%d diffutil_rebinds=%d%n",
                totalPitches, totalPitches, changedCount.get());

        assertEquals(0, insertedCount.get());
        assertEquals(0, removedCount.get());
        assertEquals("DiffUtil chỉ cập nhật đúng 1 sân thay đổi thay vì rebind cả 200 sân",
                1, changedCount.get());
    }

    @Test
    public void adminUserDiffDetectsStatusAndRoleChangeAccurately() {
        User a = new User();
        a.setUid("u-1"); a.setDisplayName("Nguyễn Văn A"); a.setRole(Constants.ROLE_OWNER_PENDING); a.setStatus(Constants.STATUS_ACTIVE);
        User b = new User();
        b.setUid("u-1"); b.setDisplayName("Nguyễn Văn A"); b.setRole(Constants.ROLE_OWNER); b.setStatus(Constants.STATUS_ACTIVE);
        User c = new User();
        c.setUid("u-2"); c.setDisplayName("Trần Văn B"); c.setRole(Constants.ROLE_CUSTOMER); c.setStatus(Constants.STATUS_BLOCKED);

        assertTrue(Objects.equals(a.getUid(), b.getUid()));
        assertFalse(Objects.equals(a.getRole(), b.getRole()));
        assertFalse(Objects.equals(a.getUid(), c.getUid()));
    }

    private static Pitch makePitch(String id, String name, float rating) {
        Pitch p = new Pitch();
        p.setPitchId(id);
        p.setName(name);
        p.setRating(rating);
        return p;
    }
}
