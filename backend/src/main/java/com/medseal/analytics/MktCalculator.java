package com.medseal.analytics;

import org.springframework.stereotype.Component;

import java.util.List;

/**
 * USP <1079> Arrhenius Mean Kinetic Temperature (MKT) Engine.
 * Evaluates cumulative non-linear thermal degradation stress across cold-chain transit.
 */
@Component
public class MktCalculator {

    // Activation energy ΔH = 83.144 kJ/mol, Gas constant R = 8.3144 J/(mol·K) => ΔH/R = 10000 K
    private static final double DELTA_H_OVER_R = 10_000.0;
    private static final double KELVIN_OFFSET = 273.15;

    public double calculateCelsius(List<Double> temperaturesCelsius) {
        if (temperaturesCelsius == null || temperaturesCelsius.isEmpty()) {
            throw new IllegalArgumentException("At least one temperature sample is required for MKT");
        }
        double boltzmannSum = 0.0;
        for (double tempC : temperaturesCelsius) {
            double tempK = tempC + KELVIN_OFFSET;
            if (tempK <= 0.0) {
                throw new IllegalArgumentException("Temperature cannot be at or below absolute zero");
            }
            boltzmannSum += Math.exp(-DELTA_H_OVER_R / tempK);
        }
        return calculateFromBoltzmannSum(boltzmannSum, temperaturesCelsius.size());
    }

    public double calculateFromBoltzmannSum(double boltzmannSum, long sampleCount) {
        if (sampleCount <= 0 || boltzmannSum <= 0.0) {
            throw new IllegalArgumentException("Invalid MKT sample count or Boltzmann sum");
        }
        double meanBoltzmann = boltzmannSum / sampleCount;
        double mktKelvin = DELTA_H_OVER_R / (-Math.log(meanBoltzmann));
        return Math.round((mktKelvin - KELVIN_OFFSET) * 100.0) / 100.0;
    }

    public double singleSampleBoltzmannFactor(double tempCelsius) {
        return Math.exp(-DELTA_H_OVER_R / (tempCelsius + KELVIN_OFFSET));
    }
}
