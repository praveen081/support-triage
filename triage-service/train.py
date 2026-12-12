"""Train the triage model and print its held-out metrics.

    python train.py                # writes models/model.joblib and models/metrics.json
    python train.py --samples 8000
"""
import argparse

from app.model import train_and_save


def main() -> None:
    parser = argparse.ArgumentParser(description="Train the ticket triage model")
    parser.add_argument("--out", default="models", help="output directory")
    parser.add_argument("--samples", type=int, default=6000, help="synthetic training samples")
    parser.add_argument("--seed", type=int, default=42)
    args = parser.parse_args()

    metrics = train_and_save(args.out, n_samples=args.samples, seed=args.seed)
    print(f"Dataset : {metrics['dataset']}")
    print(f"Train/test sizes: {metrics['n_train']} / {metrics['n_test']}")
    for target in ("category", "priority"):
        m = metrics[target]
        print(f"{target:9s} accuracy={m['accuracy']:.3f}  macro-F1={m['macro_f1']:.3f}")
    print(f"Saved to {args.out}/")


if __name__ == "__main__":
    main()
