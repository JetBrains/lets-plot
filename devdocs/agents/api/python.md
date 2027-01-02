# Python API

Source: `python-package/lets_plot/`

## Parameter names

- If you add a parameter that ggplot2 has, you must use the ggplot2 name. Do not rename existing parameters.
- You must replace each dot in the ggplot2 name with an underscore. Example: `na.rm` becomes `na_rm`.
- You must not add an underscore that ggplot2 does not have. Example: `ncol` stays `ncol`, not `n_col`.
- You must compare a parameter name from an issue with ggplot2 before you use it.

Compared with ggplot2 4.0.1: no Lets-Plot parameter differs from the ggplot2 parameter only in its separators.
