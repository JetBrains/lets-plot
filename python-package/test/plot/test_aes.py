#
# Copyright (c) 2019. JetBrains s.r.o.
# Use of this source code is governed by the MIT license that can be found in the LICENSE file.
#
import typing
from inspect import Parameter, signature

import pytest

import lets_plot as gg


@pytest.mark.skipif(not hasattr(typing, 'get_overloads'), reason='Requires Python 3.11')
def test_aes_parameter_hints():
    known, custom = typing.get_overloads(gg.aes)
    params = signature(known).parameters
    for name in ('color', 'fill', 'group', 'slope', 'radius'):
        assert params[name].kind == Parameter.KEYWORD_ONLY
    assert signature(custom).parameters['kwargs'].kind == Parameter.VAR_KEYWORD


def test_keyword_mapping_order():
    spec = gg.aes('a', 'b', size='s', custom='d', color='c')
    assert list(spec.props()) == ['x', 'y', 'size', 'custom', 'color']


def test_mixed_mappings():
    spec = gg.aes('a', 'b', color='c', group=[], alpha=0, custom='d')
    assert spec.as_dict() == dict(x='a', y='b', color='c', group=[], alpha=0, custom='d')


def test_explicit_none_mapping():
    spec = gg.aes(color=None, custom=None)
    assert spec.props() == dict(x=None, y=None, color=None, custom=None)
    assert spec.as_dict() == {}


class TestWithListArgs:
    result_empty = {}
    result_xy = {'x': 'xVar', 'y': 'yVar'}

    @pytest.mark.parametrize('args,expected', [
        ([], result_empty),
        (['xVar', 'yVar'], result_xy),
    ])
    def test_aes(self, args, expected):
        spec = gg.aes(*args)
        assert spec.as_dict() == expected


class TestWithDictArgs:
    result_kwargs = {'x': 'xVar', 'y': 'yVar', 'size': 'sizeVar'}

    @pytest.mark.parametrize('args,expected', [
        (result_kwargs, result_kwargs),
    ])
    def test_aes(self, args, expected):
        spec = gg.aes(**args)
        assert spec.as_dict() == expected
