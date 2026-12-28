//! Lock-free Single-Producer Single-Consumer (SPSC) ring buffer for real-time audio threads.
//!
//! Zero heap allocations after construction; uses Acquire/Release atomic ordering so
//! the decode thread can feed f64 PCM frames safely to the OS real-time audio callback.

use std::cell::UnsafeCell;
use std::sync::atomic::{AtomicUsize, Ordering};
use std::sync::Arc;

struct RingInner<T> {
    buffer: Box<[UnsafeCell<T>]>,
    mask: usize,
    head: AtomicUsize, // Written by consumer, read by producer
    tail: AtomicUsize, // Written by producer, read by consumer
}

// SAFETY: SPSC protocol guarantees producer only mutates indices in [tail, head + cap)
// and consumer only reads indices in [head, tail), synchronized via Acquire/Release.
unsafe impl<T: Send> Sync for RingInner<T> {}
unsafe impl<T: Send> Send for RingInner<T> {}

pub struct Producer<T> {
    inner: Arc<RingInner<T>>,
}

pub struct Consumer<T> {
    inner: Arc<RingInner<T>>,
}

/// Creates a lock-free SPSC ring buffer. `min_capacity` is rounded up to the next power of two.
pub fn spsc_ring_buffer<T: Default + Copy>(min_capacity: usize) -> (Producer<T>, Consumer<T>) {
    let cap = min_capacity.max(2).next_power_of_two();
    let mut vec = Vec::with_capacity(cap);
    for _ in 0..cap {
        vec.push(UnsafeCell::new(T::default()));
    }
    let inner = Arc::new(RingInner {
        buffer: vec.into_boxed_slice(),
        mask: cap - 1,
        head: AtomicUsize::new(0),
        tail: AtomicUsize::new(0),
    });
    (
        Producer {
            inner: Arc::clone(&inner),
        },
        Consumer { inner },
    )
}

impl<T: Copy> Producer<T> {
    pub fn capacity(&self) -> usize {
        self.inner.buffer.len()
    }

    pub fn push_slice(&mut self, data: &[T]) -> usize {
        let cap = self.inner.buffer.len();
        let tail = self.inner.tail.load(Ordering::Relaxed);
        let head = self.inner.head.load(Ordering::Acquire);
        let free = cap - tail.wrapping_sub(head);
        let to_write = data.len().min(free);

        for (i, &item) in data.iter().take(to_write).enumerate() {
            let idx = tail.wrapping_add(i) & self.inner.mask;
            // SAFETY: Single producer owns slots [tail, tail + free).
            unsafe {
                *self.inner.buffer[idx].get() = item;
            }
        }

        self.inner
            .tail
            .store(tail.wrapping_add(to_write), Ordering::Release);
        to_write
    }
}

impl<T: Copy> Consumer<T> {
    pub fn available(&self) -> usize {
        let head = self.inner.head.load(Ordering::Relaxed);
        let tail = self.inner.tail.load(Ordering::Acquire);
        tail.wrapping_sub(head)
    }

    pub fn pop_slice(&mut self, out: &mut [T]) -> usize {
        let head = self.inner.head.load(Ordering::Relaxed);
        let tail = self.inner.tail.load(Ordering::Acquire);
        let avail = tail.wrapping_sub(head);
        let to_read = out.len().min(avail);

        for (i, slot) in out.iter_mut().take(to_read).enumerate() {
            let idx = head.wrapping_add(i) & self.inner.mask;
            // SAFETY: Single consumer owns slots [head, head + avail).
            unsafe {
                *slot = *self.inner.buffer[idx].get();
            }
        }

        self.inner
            .head
            .store(head.wrapping_add(to_read), Ordering::Release);
        to_read
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn lock_free_spsc_roundtrip_wraparound() {
        let (mut tx, mut rx) = spsc_ring_buffer::<f64>(8);
        assert_eq!(tx.capacity(), 8);

        assert_eq!(tx.push_slice(&[1.0, 2.0, 3.0, 4.0, 5.0]), 5);
        let mut out = [0.0; 3];
        assert_eq!(rx.pop_slice(&mut out), 3);
        assert_eq!(out, [1.0, 2.0, 3.0]);

        // Wrap around capacity boundary
        assert_eq!(tx.push_slice(&[6.0, 7.0, 8.0, 9.0, 10.0, 11.0]), 6);
        let mut out2 = [0.0; 8];
        assert_eq!(rx.pop_slice(&mut out2), 8);
        assert_eq!(out2, [4.0, 5.0, 6.0, 7.0, 8.0, 9.0, 10.0, 11.0]);
    }
}
