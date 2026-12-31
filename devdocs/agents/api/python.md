# Python API

Source: `python-package/lets_plot/`

## Parameter names

- If ggplot2 has the parameter, you should use the ggplot2 name.
- You should replace each dot in the ggplot2 name with an underscore. Example: `na.rm` becomes `na_rm`.
- You should not add an underscore that ggplot2 does not have. Example: `ncol` stays `ncol`, not `n_col`.
- Do not copy a parameter name from an issue. Compare it with ggplot2 first.

Compared with ggplot2 4.0.1: no Lets-Plot parameter differs from the ggplot2 parameter only in its separators.
