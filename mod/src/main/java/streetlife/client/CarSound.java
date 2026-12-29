package streetlife.client;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import streetlife.Registry;
import streetlife.car.CarEntity;

/** A looping engine or siren that follows its car. */
final class CarSound extends AbstractTickableSoundInstance {
    private final CarEntity car;
    private final boolean siren;

    CarSound(CarEntity car, boolean siren) {
        super(siren ? Registry.SIREN.get() : Registry.ENGINE.get(), SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
        this.car = car;
        this.siren = siren;
        looping = true;
        delay = 0;
        volume = siren ? 1.4F : 0.05F;
        tick();
    }

    @Override
    public void tick() {
        if (car.isRemoved() || (siren ? !car.siren() : !car.isVehicle())) {
            stop();
            return;
        }
        x = car.getX();
        y = car.getY();
        z = car.getZ();
        if (siren) return;
        float v = (float) Mth.clamp(car.measuredSpeed / car.type().speed, 0, 1.2);
        // Four gears: the pitch falls at every change.
        float gear = v * 4 % 1;
        float want = v < 0.02F ? 0.55F : 0.7F + v * 0.45F + gear * 0.28F;
        pitch += (want - pitch) * 0.3F;
        volume += (0.22F + v * 0.4F - volume) * 0.2F;
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}
