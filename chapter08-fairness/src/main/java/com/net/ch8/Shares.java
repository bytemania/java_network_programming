package com.net.ch8;

import java.util.Arrays;

/** Three ways to share 12 units among four clients. */
final class Shares {

    static final double CAPACITY = 12;

    static void main() {
        double[] wants = {1, 2, 6, 20};                    // sorted, smallest first
        double[] fair = maxMin(wants);
        IO.println("wanted               " + Arrays.toString(wants));
        print("greedy client first", new double[] {0, 0, 0, 12}, fair);
        print("a quarter for each", new double[] {1, 2, 3, 3}, fair);
        print("max-min fair", fair, fair);
    }

    /** No client gets more than it wants. What is left over goes to the others. */
    static double[] maxMin(double[] wants) {
        double[] gets = new double[wants.length];
        double left = CAPACITY;
        for (int i = 0; i < wants.length; i++) {
            double equalShare = left / (wants.length - i);
            gets[i] = Math.min(wants[i], equalShare);
            left -= gets[i];
        }
        return gets;
    }

    /** Jain's index: 1 if all get their fair share, 1/n if one gets everything. */
    static double jain(double[] gets, double[] fair) {
        double sum = 0, squares = 0;
        for (int i = 0; i < gets.length; i++) {
            double x = gets[i] / fair[i];
            sum += x;
            squares += x * x;
        }
        return sum * sum / (gets.length * squares);
    }

    static void print(String name, double[] gets, double[] fair) {
        IO.println("%-20s %-22s sum %4.1f  index %.2f".formatted(name,
                Arrays.toString(gets), Arrays.stream(gets).sum(), jain(gets, fair)));
    }
}
