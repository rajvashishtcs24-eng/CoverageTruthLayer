"""Statistical engine computing Beta-Binomial posterior and 95% credible intervals."""
from typing import Tuple
from scipy.stats import beta


class StatisticsEngine:
    """Computes Bayesian Beta posterior and credible intervals for connectivity success probability.

    Prior: Beta(alpha_0 = 1, beta_0 = 1) (Uniform flat prior)
    Posterior: Beta(1 + successes, 1 + failures)
    """

    @staticmethod
    def calculate_posterior(
        successes: int, failures: int
    ) -> Tuple[float, float, float, float, float]:
        """Calculates posterior parameters, mean, and 95% equal-tailed credible interval.

        Returns: (alpha, beta_param, posterior_mean, ci_lower, ci_upper)
        """
        a = 1.0 + float(successes)
        b = 1.0 + float(failures)

        mean_val = a / (a + b)

        # 95% equal-tailed interval: 2.5th and 97.5th percentiles
        ci_lower = float(beta.ppf(0.025, a, b))
        ci_upper = float(beta.ppf(0.975, a, b))

        return a, b, mean_val, ci_lower, ci_upper
