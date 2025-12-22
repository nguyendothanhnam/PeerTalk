package com.p2p.service;

import javax.sound.sampled.*;
import java.io.File;

public class AudioRecorder {

    private TargetDataLine line;
    private File output;

    public File start() throws Exception {

        AudioFormat format = new AudioFormat(
                16000, 16, 1, true, true
        );

        DataLine.Info info =
                new DataLine.Info(TargetDataLine.class, format);

        line = (TargetDataLine) AudioSystem.getLine(info);
        line.open(format);
        line.start();

        output = File.createTempFile("voice_", ".wav");

        new Thread(() -> {
            try (AudioInputStream ais =
                         new AudioInputStream(line)) {
                AudioSystem.write(
                        ais,
                        AudioFileFormat.Type.WAVE,
                        output
                );
            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();

        return output;
    }

    public void stop() {
        if (line != null) {
            line.stop();
            line.close();
        }
    }
}
