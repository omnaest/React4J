package org.omnaest.react4j.push;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import org.springframework.test.web.servlet.MvcResult;

/**
 * Test support: reads the frames written so far into a MockMvc async {@code text/event-stream} response, and waits, bounded, for a condition on
 * them (the writer runs on another thread).
 */
final class SseStreams
{
    static record Frame(String event, String data, String comment) {
    }

    private SseStreams()
    {
    }

    static String contentOf(MvcResult stream)
    {
        try
        {
            return stream.getResponse()
                         .getContentAsString();
        }
        catch (Exception e)
        {
            throw new IllegalStateException(e);
        }
    }

    static List<Frame> framesOf(MvcResult stream)
    {
        List<Frame> frames = new ArrayList<>();
        for (String block : contentOf(stream).split("\n\n"))
        {
            String event = null;
            String data = null;
            String comment = null;
            for (String line : block.split("\n"))
            {
                if (line.startsWith("event:"))
                {
                    event = line.substring("event:".length());
                }
                else if (line.startsWith("data:"))
                {
                    data = line.substring("data:".length());
                }
                else if (line.startsWith(":"))
                {
                    comment = line.substring(1);
                }
            }
            if (event != null || data != null || comment != null)
            {
                frames.add(new Frame(event, data, comment));
            }
        }
        return frames;
    }

    static List<Frame> pushFramesOf(MvcResult stream)
    {
        return framesOf(stream).stream()
                               .filter(frame -> "push".equals(frame.event()))
                               .toList();
    }

    static List<Frame> awaitFrames(MvcResult stream, Predicate<List<Frame>> condition, Duration timeout)
    {
        long deadline = System.nanoTime() + timeout.toNanos();
        List<Frame> frames = framesOf(stream);
        while (!condition.test(frames) && System.nanoTime() < deadline)
        {
            try
            {
                Thread.sleep(20);
            }
            catch (InterruptedException e)
            {
                Thread.currentThread()
                      .interrupt();
                break;
            }
            frames = framesOf(stream);
        }
        return frames;
    }
}
