package org.crac.impl;

import org.crac.Context;
import org.crac.Resource;
import org.testng.annotations.Test;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.concurrent.atomic.AtomicReference;

import static org.testng.Assert.assertSame;

@Test
public class ContextClassLoaderTest {

    private static class RecordingResource implements Resource {
        final AtomicReference<ClassLoader> before = new AtomicReference<>();
        final AtomicReference<ClassLoader> after = new AtomicReference<>();

        @Override
        public void beforeCheckpoint(Context<? extends Resource> context) {
            before.set(Thread.currentThread().getContextClassLoader());
        }

        @Override
        public void afterRestore(Context<? extends Resource> context) {
            after.set(Thread.currentThread().getContextClassLoader());
        }
    }

    // The JDK calls every resource on the thread that requested the checkpoint; the callbacks see the context class
    // loader of the thread that registered the resource, and the calling thread's one is restored afterwards.
    public void callbacksRunWithRegisteringThreadsContextClassLoader() throws Throwable {
        ClassLoader registering = new URLClassLoader(new URL[0], null);
        RecordingResource resource = new RecordingResource();
        ResourceWrapper[] wrapper = new ResourceWrapper[1];
        Thread thread = new Thread(() -> wrapper[0] = new ResourceWrapper(resource));
        thread.setContextClassLoader(registering);
        thread.start();
        thread.join();

        ClassLoader own = Thread.currentThread().getContextClassLoader();
        wrapper[0].invoke(null, Resource.class.getMethod("beforeCheckpoint", Context.class), new Object[]{null});
        assertSame(Thread.currentThread().getContextClassLoader(), own);
        wrapper[0].invoke(null, Resource.class.getMethod("afterRestore", Context.class), new Object[]{null});
        assertSame(Thread.currentThread().getContextClassLoader(), own);

        assertSame(resource.before.get(), registering);
        assertSame(resource.after.get(), registering);
    }
}
