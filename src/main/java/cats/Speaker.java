package cats;

import java.util.function.Consumer;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;

/** Plays 16-bit mono PCM as it arrives. */
final class Speaker implements Consumer<byte[]>, AutoCloseable {
    private final SourceDataLine line;
    private byte[] rest = new byte[0]; // half of a sample left over from the previous chunk

    Speaker() throws LineUnavailableException {
        AudioFormat format = new AudioFormat(Voice.SAMPLE_RATE, 16, 1, true, false);
        line = AudioSystem.getSourceDataLine(format);
        line.open(format);
        line.start();
    }

    @Override
    public void accept(byte[] chunk) {
        byte[] samples = join(rest, chunk);
        int whole = samples.length - samples.length % 2;
        line.write(samples, 0, whole);
        rest = whole == samples.length ? new byte[0] : new byte[] {samples[whole]};
    }

    static byte[] join(byte[] a, byte[] b) {
        byte[] out = java.util.Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, out, a.length, b.length);
        return out;
    }

    @Override
    public void close() {
        line.drain();
        line.close();
    }
}
