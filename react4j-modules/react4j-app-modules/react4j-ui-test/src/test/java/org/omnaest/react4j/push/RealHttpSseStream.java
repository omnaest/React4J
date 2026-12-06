package org.omnaest.react4j.push;

import static org.junit.jupiter.api.Assertions.fail;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * A {@code text/event-stream} response read over a real socket (plan-363 S3): one reader thread parses the body into frames and hands them to the
 * test through a queue, so every wait is bounded and no test thread ever blocks on the socket itself. Comment lines (the server's
 * {@code : keepalive}) are not frames and are skipped, exactly as a browser's {@code EventSource} skips them. Test infrastructure only.
 */
final class RealHttpSseStream implements AutoCloseable
{
    /**
     * One dispatched server-sent event: its {@code event:} type and its {@code data:} payload.
     */
    record Frame(String event, String data) {
    }

    private static final Frame              END_OF_STREAM = new Frame("<end-of-stream>", "");

    private final HttpResponse<InputStream> response;
    private final BlockingQueue<Frame>      frames        = new LinkedBlockingQueue<>();
    private volatile boolean                closed        = false;

    RealHttpSseStream(HttpResponse<InputStream> response)
    {
        this.response = response;
        Thread reader = new Thread(this::readFrames, "real-http-sse-reader");
        reader.setDaemon(true);
        reader.start();
    }

    int statusCode()
    {
        return this.response.statusCode();
    }

    String contentType()
    {
        return this.header("Content-Type");
    }

    String header(String name)
    {
        return this.response.headers()
                            .firstValue(name)
                            .orElse("");
    }

    /**
     * The next frame, failing the test if none arrives within the timeout or the stream ends first.
     */
    Frame awaitFrame(Duration timeout) throws InterruptedException
    {
        Frame frame = this.frames.poll(timeout.toMillis(), TimeUnit.MILLISECONDS);
        if (frame == null)
        {
            fail("No server-sent event arrived within " + timeout);
        }
        if (frame == END_OF_STREAM)
        {
            fail("The stream ended while a frame was expected");
        }
        return frame;
    }

    /**
     * Waits until the server ends the stream and returns the frames that arrived before the end, failing the test if the stream is still open when
     * the timeout elapses.
     */
    List<Frame> awaitEndOfStream(Duration timeout) throws InterruptedException
    {
        List<Frame> framesBeforeEnd = new ArrayList<>();
        long deadline = System.nanoTime() + timeout.toNanos();
        while (true)
        {
            long remainingNanos = deadline - System.nanoTime();
            Frame frame = this.frames.poll(Math.max(0, remainingNanos), TimeUnit.NANOSECONDS);
            if (frame == null)
            {
                fail("The stream was still open after " + timeout + "; frames meanwhile: " + framesBeforeEnd);
            }
            if (frame == END_OF_STREAM)
            {
                return framesBeforeEnd;
            }
            framesBeforeEnd.add(frame);
        }
    }

    @Override
    public void close() throws IOException
    {
        this.closed = true;
        this.response.body()
                     .close();
    }

    private void readFrames()
    {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(this.response.body(), StandardCharsets.UTF_8)))
        {
            String event = null;
            StringBuilder data = null;
            String line;
            while ((line = reader.readLine()) != null)
            {
                if (line.isEmpty())
                {
                    if (event != null || data != null)
                    {
                        this.frames.add(new Frame(event != null ? event : "message", data != null ? data.toString() : ""));
                    }
                    event = null;
                    data = null;
                }
                else if (line.startsWith("event:"))
                {
                    event = withoutLeadingSpace(line.substring("event:".length()));
                }
                else if (line.startsWith("data:"))
                {
                    data = (data == null ? new StringBuilder() : data.append('\n')).append(withoutLeadingSpace(line.substring("data:".length())));
                }
            }
            this.frames.add(END_OF_STREAM);
        }
        catch (IOException e)
        {
            if (!this.closed)
            {
                this.frames.add(new Frame("<read-error>", String.valueOf(e)));
            }
        }
    }

    private static String withoutLeadingSpace(String value)
    {
        return value.startsWith(" ") ? value.substring(1) : value;
    }
}
